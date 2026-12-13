package android.media;
public class ToneGenerator { public static int beeps=0; public static final int TONE_PROP_BEEP=24,TONE_PROP_ACK=25,TONE_PROP_NACK=26;
 public ToneGenerator(int s,int v){} public boolean startTone(int t,int ms){beeps++;return true;} public void release(){} }