# Chord sequences transcribed from the Tab4U PDFs (order of the chart, repeats as written)
def seq(s): return s.split()

S1 = seq("""Am Dm F G Am Dm G Am
Dm Am C G Dm Am Dm E4 Dm Am E Bm7b5
Dm Am C G Dm Am Dm E4 Dm Am E Bm7b5
C F G G4 Dm F G Am Dm C F G Am Dm C F G Am Dm C F Em Dm
F Dm Am G
Dm Am C G Dm Am Dm E4 Dm Am E Bm7b5
Am Dm Dm G C Dm Am Dm E4 Bm7b5 E Am
C F G G4 Dm F G Am Dm C F G Am Dm
Db Gb Ab Bbm Ebm Db Gb Bbm Ebm Gb Ebm Bbm Ab
Am Am Dm C Am Am Dm C""")

S2 = seq("""A F#m A F#m
D F#m C#m E D F#m A E D F#m C#m E D F#m E E
A F#m A E D A F#m A E D
A F#m A E D A F#m A E D
A F#m A F#m
D F#m C#m E D F#m A E D F#m C#m E D F#m E E
A F#m A E D A F#m A E D A F#m A E D A F#m D E D
D G Bm A D G F C#m
Bb Gm Bb F Eb Bb Gm Bb F Eb Bb Gm Bb F Eb Bb Gm Bb F Eb
A D C#m D A D C#m D""")

S3 = seq("Am G Am Am G Am Am Em Dm Am Em Dm Am Dm G C Am Dm G C")  # looped in alignment

S4 = seq("""Bb Fm Eb Bb Fm
Fm Bbm Fm Gdim Ab Db Ab Fm Bbm Fm C C4 Db
Fm Bbm Fm Gdim Ab Bbm Cm Fm Bbm Fm C Fm C C4
Fm Bbm Fm Fm Bbm Ab Bbm Ab Fm Bbm Cm Fm C C4 Gm7b5 Bbm
Fm Bbm Fm Fm Bbm Ab Bbm F Fm C Bb Cm Fm C Gm7b5
Fm Fm Bbm Bbm Fm Fm Bbm Bbm Bbm Gm7b5 Fm Fm Gm7b5 C7 Fm Fm
Fm Bbm Fm Gdim Ab Bbm Cm Fm Bbm Fm Fm C C4 Fm Bbm Fm Fm Bbm Ab
Bbm F Fm Ab C Bb Cm Bbm Fm C Gm7b5 Fm C7 Gm7b5 Fm
Bb Fm Gdim Fm Bb Fm Gdim Fm""")

SONGS = {"s1": (S1, False), "s2": (S2, False), "s3": (S3, True), "s4": (S4, False)}