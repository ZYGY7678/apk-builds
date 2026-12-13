import java.io.*; import java.lang.reflect.*; import java.util.*;
public class T {
  public static void main(String[] a) throws Exception {
    Class<?> c = Class.forName("com.simple.contacts.ContactImporter");
    Method pv = c.getDeclaredMethod("parseVcf", BufferedReader.class); pv.setAccessible(true);
    Method pc = c.getDeclaredMethod("parseCsv", String.class); pc.setAccessible(true);
    String vcf = "BEGIN:VCARD\r\nVERSION:2.1\r\nN;CHARSET=UTF-8;ENCODING=QUOTED-PRINTABLE:=D7=9B=D7=94=D7=9F;=D7=99=D7=A9=D7=A8=D7=90=\r\n=D7=9C;;;\r\nFN:\u05d9\u05e9\u05e8\u05d0\u05dc \u05db\u05d4\u05df\r\nTEL;CELL:050-1234567\r\nPHOTO;ENCODING=BASE64;JPEG:/9j/4AAQSkZJRgABAQ\r\n AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA\r\n BBBBBBBB\r\n\r\nEMAIL:a@b.com\r\nNOTE:hello\\, world\r\nEND:VCARD\r\nBEGIN:VCARD\r\nVERSION:3.0\r\nitem1.TEL;type=pref:tel:+972501112222\r\nFN:Second\r\nORG:Acme;Dept\r\nPHOTO;ENCODING=b;TYPE=JPEG:AAAA\r\n BBBB\r\nEND:VCARD\r\n";
    List<?> r = (List<?>) pv.invoke(null, new BufferedReader(new StringReader(vcf)));
    for (Object e : r) { Class<?> k=e.getClass(); for (String f : new String[]{"name","company","title","note","phones","emails"}) { Field fl=k.getDeclaredField(f); fl.setAccessible(true); System.out.print(f+"="+fl.get(e)+" | "); } System.out.println(); }
    String csv = "First Name,Last Name,Phone 1 - Type,Phone 1 - Value,E-mail 1 - Value,Organization 1 - Name,Organization 1 - Title\nדני,כהן,Mobile,0501234567,d@x.com,Acme,Boss\n";
    r = (List<?>) pc.invoke(null, csv);
    for (Object e : r) { Class<?> k=e.getClass(); for (String f : new String[]{"name","company","title","phones","emails"}) { Field fl=k.getDeclaredField(f); fl.setAccessible(true); System.out.print(f+"="+fl.get(e)+" | "); } System.out.println(); }
  }
}