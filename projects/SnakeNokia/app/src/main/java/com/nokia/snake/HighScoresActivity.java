package com.nokia.snake;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import java.util.List;

public class HighScoresActivity extends AppCompatActivity {

    private ListView listView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_high_scores);

        listView = findViewById(R.id.lvScores);
        loadScores();

        findViewById(R.id.btnClear).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                new AlertDialog.Builder(HighScoresActivity.this)
                        .setTitle("נקה שיאים")
                        .setMessage("למחוק את כל השיאים?")
                        .setPositiveButton("כן", new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface d, int w) {
                                HighScoreManager.clearScores(HighScoresActivity.this);
                                loadScores();
                            }
                        })
                        .setNegativeButton("לא", null)
                        .show();
            }
        });
    }

    private void loadScores() {
        final List<HighScoreManager.Entry> scores = HighScoreManager.getScores(this);

        ArrayAdapter<HighScoreManager.Entry> adapter = new ArrayAdapter<HighScoreManager.Entry>(
                this, R.layout.score_item, scores) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                if (convertView == null) {
                    convertView = getLayoutInflater().inflate(R.layout.score_item, parent, false);
                }
                TextView tvRank = convertView.findViewById(R.id.tvRank);
                TextView tvName = convertView.findViewById(R.id.tvName);
                TextView tvScore = convertView.findViewById(R.id.tvScore);

                HighScoreManager.Entry entry = scores.get(position);
                tvRank.setText(String.valueOf(position + 1) + ".");
                tvName.setText(entry.name);
                tvScore.setText(String.valueOf(entry.score));
                return convertView;
            }
        };

        listView.setAdapter(adapter);
    }
}