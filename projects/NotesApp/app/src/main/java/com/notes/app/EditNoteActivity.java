package com.notes.app;

import android.content.Intent;
import android.os.Bundle;
import android.support.v7.app.AppCompatActivity;
import android.support.v7.widget.Toolbar;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

public class EditNoteActivity extends AppCompatActivity {

    private EditText etTitle;
    private EditText etContent;
    private NotesDatabase db;
    private long noteId = -1;
    private int colorIndex = 0;
    private LinearLayout colorBar;

    private static final int[] COLOR_VIEWS = {
        R.id.color_0, R.id.color_1, R.id.color_2, R.id.color_3, R.id.color_4
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_edit_note);

        Toolbar toolbar = (Toolbar) findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle("");
        }

        db = NotesDatabase.getInstance(this);
        etTitle = (EditText) findViewById(R.id.et_title);
        etContent = (EditText) findViewById(R.id.et_content);
        colorBar = (LinearLayout) findViewById(R.id.color_bar);

        // Receive existing note data
        Intent intent = getIntent();
        if (intent.hasExtra("note_id")) {
            noteId = intent.getLongExtra("note_id", -1);
            etTitle.setText(intent.getStringExtra("note_title"));
            etContent.setText(intent.getStringExtra("note_content"));
            colorIndex = intent.getIntExtra("note_color", 0);
            // Move cursor to end
            etContent.setSelection(etContent.length());
        }

        setupColorPicker();
        applyNoteColor();

        // Focus content if new note
        if (noteId == -1) {
            etTitle.requestFocus();
        }
    }

    private void setupColorPicker() {
        for (int i = 0; i < COLOR_VIEWS.length; i++) {
            final int index = i;
            View colorView = findViewById(COLOR_VIEWS[i]);
            if (colorView != null) {
                colorView.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        colorIndex = index;
                        applyNoteColor();
                        updateColorSelection();
                    }
                });
            }
        }
        updateColorSelection();
    }

    private void applyNoteColor() {
        int[] colors = {
            R.color.note_color_0, R.color.note_color_1, R.color.note_color_2,
            R.color.note_color_3, R.color.note_color_4
        };
        int color = getResources().getColor(colors[colorIndex % colors.length]);
        View rootLayout = findViewById(R.id.root_layout);
        if (rootLayout != null) rootLayout.setBackgroundColor(color);
    }

    private void updateColorSelection() {
        for (int i = 0; i < COLOR_VIEWS.length; i++) {
            View v = findViewById(COLOR_VIEWS[i]);
            if (v != null) {
                v.setAlpha(i == colorIndex ? 1.0f : 0.4f);
                v.setScaleX(i == colorIndex ? 1.3f : 1.0f);
                v.setScaleY(i == colorIndex ? 1.3f : 1.0f);
            }
        }
    }

    private void saveNote() {
        String title = etTitle.getText().toString().trim();
        String content = etContent.getText().toString().trim();

        if (title.isEmpty() && content.isEmpty()) {
            Toast.makeText(this, R.string.empty_note_discarded, Toast.LENGTH_SHORT).show();
            setResult(RESULT_CANCELED);
            finish();
            return;
        }

        if (noteId == -1) {
            Note note = new Note(title, content);
            note.setColorIndex(colorIndex);
            db.insertNote(note);
        } else {
            Note note = new Note(title, content);
            note.setId(noteId);
            note.setTimestamp(System.currentTimeMillis());
            note.setColorIndex(colorIndex);
            db.updateNote(note);
        }

        setResult(RESULT_OK);
        finish();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_edit, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();
        if (id == android.R.id.home) {
            saveNote();
            return true;
        } else if (id == R.id.action_save) {
            saveNote();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    public void onBackPressed() {
        saveNote();
    }
}
