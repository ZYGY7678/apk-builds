package com.tab4u.pdf;
public class T { public static void main(String[] a){
 String[] in={"אקורדים לפסנתר לשיר חיים שלי - שלמה ארצי","שיר לשלום - אקורדים לפסנתר","אקורדים לפסנתר: אבא","חיים שלי אקורדים לפסנתר","שלמה ארצי - אקורדים"};
 for(String s:in) System.out.println("["+AudioJob.songName(s)+"]");}}