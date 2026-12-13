package com.hayakeypad.videowallpaper;

import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Movie;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Handler;
import android.os.SystemClock;
import android.service.wallpaper.WallpaperService;
import android.view.SurfaceHolder;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;

public class VideoWallpaperService extends WallpaperService {

    @Override
    public Engine onCreateEngine() {
        return new MediaEngine();
    }

    private class MediaEngine extends Engine {

        // Video playback
        private MediaPlayer mediaPlayer;

        // GIF playback
        private Movie movie;
        private long movieStartTime;
        private final Handler gifHandler = new Handler();
        private final Runnable gifRunnable = new Runnable() {
            @Override
            public void run() {
                drawGifFrame();
                gifHandler.postDelayed(this, 40); // ~25fps redraw
            }
        };

        private SurfaceHolder surfaceHolder;
        private boolean surfaceReady = false;
        private boolean visible = false;
        private boolean isGif = false;

        @Override
        public void onSurfaceCreated(SurfaceHolder holder) {
            super.onSurfaceCreated(holder);
            surfaceHolder = holder;
            surfaceReady = true;
            prepareMedia(holder);
        }

        @Override
        public void onSurfaceChanged(SurfaceHolder holder, int format, int width, int height) {
            super.onSurfaceChanged(holder, format, width, height);
            if (mediaPlayer != null) {
                mediaPlayer.setSurface(holder.getSurface());
            }
        }

        @Override
        public void onVisibilityChanged(boolean isVisible) {
            visible = isVisible;
            // NOTE: some custom-ROM keypad devices report visibility
            // unreliably (e.g. a stray "false" that's never followed by
            // another "true"). Treat this callback as a best-effort resume
            // hint only — never use it to hard-stop playback, or the
            // wallpaper can get stuck frozen on a single frame.
            if (!isVisible) {
                return;
            }
            if (isGif) {
                if (movie != null && surfaceReady) {
                    gifHandler.removeCallbacks(gifRunnable);
                    gifHandler.post(gifRunnable);
                }
                return;
            }
            if (mediaPlayer == null) return;
            try {
                mediaPlayer.start();
            } catch (IllegalStateException e) {
                // player not in a state to start; ignore
            }
        }

        @Override
        public void onSurfaceDestroyed(SurfaceHolder holder) {
            super.onSurfaceDestroyed(holder);
            surfaceReady = false;
            gifHandler.removeCallbacks(gifRunnable);
            releasePlayer();
        }

        @Override
        public void onDestroy() {
            super.onDestroy();
            gifHandler.removeCallbacks(gifRunnable);
            releasePlayer();
        }

        private void prepareMedia(SurfaceHolder holder) {
            SharedPreferences prefs = getSharedPreferences(
                    SettingsActivity.PREFS_NAME, MODE_PRIVATE);
            String path = prefs.getString(SettingsActivity.KEY_VIDEO_PATH, "");
            if (path.isEmpty()) return;

            releasePlayer();
            gifHandler.removeCallbacks(gifRunnable);
            movie = null;

            isGif = isGifPath(path);
            if (isGif) {
                loadGif(path);
                if (movie != null && visible && surfaceReady) {
                    movieStartTime = 0;
                    gifHandler.post(gifRunnable);
                }
            } else {
                preparePlayer(holder, path);
            }
        }

        private boolean isGifPath(String path) {
            if (path.toLowerCase().endsWith(".gif")) {
                return true;
            }
            if (path.startsWith("content://")) {
                try {
                    String mime = getContentResolver().getType(Uri.parse(path));
                    return mime != null && mime.equals("image/gif");
                } catch (Exception e) {
                    return false;
                }
            }
            return false;
        }

        private void loadGif(String path) {
            InputStream is = null;
            try {
                if (path.startsWith("content://")) {
                    is = getContentResolver().openInputStream(Uri.parse(path));
                } else {
                    is = new FileInputStream(path);
                }
                movie = Movie.decodeStream(is);
            } catch (Exception e) {
                movie = null;
            } finally {
                if (is != null) {
                    try {
                        is.close();
                    } catch (IOException ignored) {
                    }
                }
            }
        }

        private void drawGifFrame() {
            if (movie == null || !surfaceReady || surfaceHolder == null) return;
            Canvas canvas = null;
            try {
                canvas = surfaceHolder.lockCanvas();
                if (canvas != null) {
                    if (movieStartTime == 0) {
                        movieStartTime = SystemClock.uptimeMillis();
                    }
                    int duration = movie.duration();
                    if (duration <= 0) duration = 1000;
                    int relTime = (int) ((SystemClock.uptimeMillis() - movieStartTime) % duration);
                    movie.setTime(relTime);

                    canvas.drawColor(Color.BLACK);
                    float scale = Math.min(
                            canvas.getWidth() / (float) movie.width(),
                            canvas.getHeight() / (float) movie.height());
                    float dx = (canvas.getWidth() - movie.width() * scale) / 2f;
                    float dy = (canvas.getHeight() - movie.height() * scale) / 2f;
                    canvas.save();
                    canvas.translate(dx, dy);
                    canvas.scale(scale, scale);
                    movie.draw(canvas, 0, 0);
                    canvas.restore();
                }
            } catch (Exception e) {
                // ignore a single bad frame, keep looping
            } finally {
                if (canvas != null) {
                    surfaceHolder.unlockCanvasAndPost(canvas);
                }
            }
        }

        private void preparePlayer(SurfaceHolder holder, String path) {
            mediaPlayer = new MediaPlayer();
            try {
                if (path.startsWith("content://")) {
                    mediaPlayer.setDataSource(
                            VideoWallpaperService.this, Uri.parse(path));
                } else {
                    mediaPlayer.setDataSource(path);
                }
                mediaPlayer.setSurface(holder.getSurface());
                mediaPlayer.setLooping(true);
                // Wallpapers are muted by default so the video doesn't
                // fight with music playback / calls.
                mediaPlayer.setVolume(0f, 0f);
                mediaPlayer.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                    @Override
                    public void onPrepared(MediaPlayer mp) {
                        if (visible && surfaceReady) {
                            mp.start();
                        }
                    }
                });
                mediaPlayer.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                    @Override
                    public boolean onError(MediaPlayer mp, int what, int extra) {
                        releasePlayer();
                        return true;
                    }
                });
                mediaPlayer.prepareAsync();
            } catch (IOException | IllegalStateException e) {
                releasePlayer();
            }
        }

        private void releasePlayer() {
            if (mediaPlayer != null) {
                try {
                    mediaPlayer.stop();
                } catch (IllegalStateException ignored) {
                }
                mediaPlayer.release();
                mediaPlayer = null;
            }
        }
    }
}
