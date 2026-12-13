package android.print;

import android.os.CancellationSignal;
import android.os.ParcelFileDescriptor;

import java.io.IOException;

/** חייב להיות בחבילה android.print כדי לגשת ל-callbacks של ההדפסה. */
public class PdfWriter {

    public interface Done {
        void onDone(boolean ok);
    }

    public static void write(final PrintDocumentAdapter adapter,
                             final ParcelFileDescriptor pfd,
                             final Done done) {
        PrintAttributes attrs = new PrintAttributes.Builder()
                .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                .setResolution(new PrintAttributes.Resolution("pdf", "pdf", 300, 300))
                .setMinMargins(new PrintAttributes.Margins(400, 400, 400, 400))
                .build();

        adapter.onStart();
        adapter.onLayout(null, attrs, new CancellationSignal(),
                new PrintDocumentAdapter.LayoutResultCallback() {
                    @Override
                    public void onLayoutFinished(PrintDocumentInfo info, boolean changed) {
                        adapter.onWrite(new PageRange[]{PageRange.ALL_PAGES}, pfd,
                                new CancellationSignal(),
                                new PrintDocumentAdapter.WriteResultCallback() {
                                    @Override
                                    public void onWriteFinished(PageRange[] pages) {
                                        finish(adapter, pfd, done, true);
                                    }

                                    @Override
                                    public void onWriteFailed(CharSequence error) {
                                        finish(adapter, pfd, done, false);
                                    }

                                    @Override
                                    public void onWriteCancelled() {
                                        finish(adapter, pfd, done, false);
                                    }
                                });
                    }

                    @Override
                    public void onLayoutFailed(CharSequence error) {
                        finish(adapter, pfd, done, false);
                    }

                    @Override
                    public void onLayoutCancelled() {
                        finish(adapter, pfd, done, false);
                    }
                }, null);
    }

    private static void finish(PrintDocumentAdapter adapter, ParcelFileDescriptor pfd,
                               Done done, boolean ok) {
        try {
            adapter.onFinish();
        } catch (Throwable ignored) {
        }
        try {
            pfd.close();
        } catch (IOException ignored) {
        }
        done.onDone(ok);
    }
}