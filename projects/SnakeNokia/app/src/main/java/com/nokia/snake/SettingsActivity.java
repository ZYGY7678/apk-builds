package com.nokia.snake;

import android.os.Bundle;
import android.view.View;
import android.widget.RadioButton;
import android.widget.RadioGroup;

import androidx.appcompat.app.AppCompatActivity;

public class SettingsActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        RadioGroup rgSpeed = findViewById(R.id.rgSpeed);
        RadioGroup rgGrid = findViewById(R.id.rgGrid);
        RadioGroup rgSound = findViewById(R.id.rgSound);

        // Load current settings
        switch (GameSettings.getSpeed(this)) {
            case GameSettings.SPEED_SLOW:   ((RadioButton)findViewById(R.id.rbSlow)).setChecked(true); break;
            case GameSettings.SPEED_FAST:   ((RadioButton)findViewById(R.id.rbFast)).setChecked(true); break;
            default:                         ((RadioButton)findViewById(R.id.rbNormal)).setChecked(true); break;
        }

        switch (GameSettings.getGrid(this)) {
            case GameSettings.GRID_SMALL:   ((RadioButton)findViewById(R.id.rbSmall)).setChecked(true); break;
            case GameSettings.GRID_LARGE:   ((RadioButton)findViewById(R.id.rbLarge)).setChecked(true); break;
            default:                         ((RadioButton)findViewById(R.id.rbMedium)).setChecked(true); break;
        }

        if (GameSettings.isSoundOn(this)) {
            ((RadioButton)findViewById(R.id.rbSoundOn)).setChecked(true);
        } else {
            ((RadioButton)findViewById(R.id.rbSoundOff)).setChecked(true);
        }

        findViewById(R.id.btnSave).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                // Speed
                RadioGroup rgs = findViewById(R.id.rgSpeed);
                int speedId = rgs.getCheckedRadioButtonId();
                if (speedId == R.id.rbSlow) GameSettings.setSpeed(SettingsActivity.this, GameSettings.SPEED_SLOW);
                else if (speedId == R.id.rbFast) GameSettings.setSpeed(SettingsActivity.this, GameSettings.SPEED_FAST);
                else GameSettings.setSpeed(SettingsActivity.this, GameSettings.SPEED_NORMAL);

                // Grid
                RadioGroup rgg = findViewById(R.id.rgGrid);
                int gridId = rgg.getCheckedRadioButtonId();
                if (gridId == R.id.rbSmall) GameSettings.setGrid(SettingsActivity.this, GameSettings.GRID_SMALL);
                else if (gridId == R.id.rbLarge) GameSettings.setGrid(SettingsActivity.this, GameSettings.GRID_LARGE);
                else GameSettings.setGrid(SettingsActivity.this, GameSettings.GRID_MEDIUM);

                // Sound
                RadioGroup rgsnd = findViewById(R.id.rgSound);
                boolean soundOn = rgsnd.getCheckedRadioButtonId() == R.id.rbSoundOn;
                GameSettings.setSoundOn(SettingsActivity.this, soundOn);

                finish();
            }
        });
    }
}
