// Example (inside an Activity). Run analysis OFF the UI thread.
// File picked with ACTION_OPEN_DOCUMENT -> Uri; no storage permission needed.
new Thread(() -> {
    try (com.chordengine.ChordEngine engine =
             new com.chordengine.ChordEngine(this, com.chordengine.ChordEngine.Model.CHORDNET_2E1D)) {
        java.util.List<com.chordengine.ChordSegment> chords =
            engine.analyzeFile(this, uri, p -> runOnUiThread(() -> progressBar.setProgress((int) (p * 100))));
        StringBuilder sb = new StringBuilder();
        for (com.chordengine.ChordSegment s : chords)
            if (!s.label.equals("N")) sb.append(String.format("%d:%02d  %s%n", (int) s.startSec / 60, (int) s.startSec % 60, s.display()));
        runOnUiThread(() -> textView.setText(sb));
    } catch (Exception e) { e.printStackTrace(); }
}).start();