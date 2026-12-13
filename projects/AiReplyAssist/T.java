import java.util.*;
public class T {
  static String norm(String s){return s.trim().replaceAll("\\s+"," ");}
  static boolean noise(String line){
    String n=norm(line); String low=n.toLowerCase(Locale.ROOT);
    if(n.length()<=16&&n.matches(".*\\d{1,2}[:.]\\d{2}.*"))return true;
    if(n.matches("^[\\d\\s%:.,/\\-+]*(am|pm|AM|PM)?$"))return true;
    String[] words={"now","עכשיו","היום","אתמול","today","yesterday","online","typing","מקליד","מקלידה","מחובר","מחוברת","נראה לאחרונה","last seen","פעיל","הקלד הודעה","type a message"};
    for(String w:words) if(low.equals(w)||low.startsWith(w+" ")) return true;
    return false;}
  public static void main(String[] a){
    for(String s:new String[]{"12:45","9:05 PM","87%","היום","נראה לאחרונה היום ב-12:40","מה שלומך?","נפגש ב-18:30 אצלי","Ok","123","אתמול"})
      System.out.println(s+" -> noise="+noise(s));
  }}