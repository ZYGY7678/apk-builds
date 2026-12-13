package com.simple.contacts;
import java.util.*;
public class T {
  static void dump(String title, ArrayList<ImportParser.Entry> l){
    System.out.println("== "+title+" ("+l.size()+")");
    for (ImportParser.Entry e : l) System.out.println("  ["+e.name+"] ph="+e.phones+" em="+e.emails+" co="+e.company+" ti="+e.title+" note="+e.note);
  }
  public static void main(String[] a) throws Exception {
    String v3 = "BEGIN:VCARD\r\nVERSION:3.0\r\nN:כהן;יוסי;;;\r\nFN:יוסי כהן\r\nTEL;TYPE=CELL:052-1234567\r\nTEL;TYPE=HOME:03-5551234\r\nEMAIL;TYPE=HOME:yossi@example.com\r\nORG:חברה בע\\, מ;\r\nTITLE:מנהל\r\nNOTE:שורה1\\nשורה2\r\nPHOTO;ENCODING=b;TYPE=JPEG:/9j/4AAQSkZJRgABAQ\r\n AAAAAAAAAAAAAAAAAAAAAAAAAAAAA==\r\nEND:VCARD\r\nBEGIN:VCARD\r\nVERSION:3.0\r\nitem1.TEL:tel:+972501112222\r\nN:;;;;\r\nFN:\r\nORG:רק חברה\r\nEND:VCARD\r\n";
    dump("vcf3", ImportParser.parse(v3));
    String qp = "BEGIN:VCARD\nVERSION:2.1\nN;CHARSET=UTF-8;ENCODING=QUOTED-PRINTABLE:=D7=9B=D7=94=D7=9F;=D7=99=D7=95=D7=A1=D7=99;;;\nFN;CHARSET=UTF-8;ENCODING=QUOTED-PRINTABLE:=D7=99=D7=95=D7=A1=D7=99 =\n=D7=9B=D7=94=D7=9F\nTEL;CELL:054-9998888\nEND:VCARD\n";
    dump("vcf-qp", ImportParser.parse(qp));
    String g = "Name,Given Name,Family Name,Organization 1 - Name,Organization 1 - Title,E-mail 1 - Type,E-mail 1 - Value,Phone 1 - Type,Phone 1 - Value,Phone 2 - Type,Phone 2 - Value\nדני לוי,דני,לוי,אקמה,סמנכ\"ל,* ,dani@x.com ::: d2@x.com,Mobile,050-1112233,Home,03-1234567\n";
    dump("google csv", ImportParser.parse(g));
    String o = "\uFEFFFirst Name;Last Name;Mobile Phone;E-mail Address\nרות;כהן;0521234567;ruth@x.com\n";
    dump("outlook csv (;)", ImportParser.parse(o));
    String h = "שם,טלפון\nמשה,0501234567\nשרה,0529876543\n";
    dump("hebrew csv", ImportParser.parse(h));
    String nh = "אבי,0501111111,a@b.com\nבני,0502222222,\n";
    dump("no header", ImportParser.parse(nh));
    // windows-1255 bytes
    byte[] w = "שם,טלפון\nדוד,0501234567\n".getBytes("windows-1255");
    dump("cp1255", ImportParser.parse(ImportParser.decode(w)));
    dump("empty", ImportParser.parse(""));
    dump("garbage", ImportParser.parse("\n\n,,,\n"));
  }
}