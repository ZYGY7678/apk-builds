package com.nokia.snake;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.view.KeyEvent;
import android.widget.EditText;

import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity {

    private SnakeView snakeView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        snakeView = findViewById(R.id.snakeView);
        snakeView.requestFocus();

        snakeView.setGameOverListener(new SnakeView.GameOverListener() {
            @Override
            public void onGameOver(int score) {
                handleGameOver(score);
            }
        });
    }

    private void handleGameOver(final int score) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (HighScoreManager.isHighScore(MainActivity.this, score)) {
                    showNameDialog(score);
                }
            }
        });
    }

    private void showNameDialog(final int score) {
        final EditText input = new EditText(this);
        input.setHint("שמך");
        input.setMaxLines(1);

        new AlertDialog.Builder(this)
                .setTitle("שיא חדש: " + score)
                .setMessage("הכנס את שמך:")
                .setView(input)
                .setPositiveButton("שמור", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String name = input.getText().toString().trim();
                        if (name.isEmpty()) name = "שחקן";
                        HighScoreManager.addScore(MainActivity.this, name, score);
                    }
                })
                .setNegativeButton("דלג", null)
                .show();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_MENU) {
            showMenu();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    private void showMenu() {
        String[] items = {"הגדרות", "טבלת שיאים"};
        new AlertDialog.Builder(this)
                .setTitle("תפריט")
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (which == 0) {
                            startActivity(new Intent(MainActivity.this, SettingsActivity.class));
                        } else {
                            startActivity(new Intent(MainActivity.this, HighScoresActivity.class));
                        }
                    }
                })
                .show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        snakeView.onResume();
        snakeView.requestFocus();
    }

    @Override
    protected void onPause() {
        super.onPause();
        snakeView.onPause();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        snakeView.cleanup();
    }
}