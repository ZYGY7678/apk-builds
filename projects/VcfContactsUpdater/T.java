import com.vcfupdater.VCardParser;
import java.nio.charset.Charset;
import java.util.*;
public class T {
  static void chk(boolean ok, String m){ System.out.println((ok?"PASS ":"FAIL ")+m); if(!ok) System.exit(1);}
  public static void main(String[] a) throws Exception {
    // 1. Android-style 2.1 with QP Hebrew + soft breaks
    String v21 = "BEGIN:VCARD\r\nVERSION:2.1\r\nN;CHARSET=UTF-8;ENCODING=QUOTED-PRINTABLE:=D7=9B=D7=94=D7=9F;=D7=9E=D7=A9=D7=94;;;\r\nFN;CHARSET=UTF-8;ENCODING=QUOTED-PRINTABLE:=D7=9E=D7=A9=D7=94 =D7=9B=D7=94=D7=9F\r\nTEL;CELL:050-123-4567\r\nTEL;WORK;FAX:03-1234567\r\nNOTE;ENCODING=QUOTED-PRINTABLE;CHARSET=UTF-8:=D7=A9=D7=95=D7=A8=D7=94 =D7=90=\r\n=D7=97=D7=AA=0A=D7=A9=D7=95=D7=A8=D7=94 2\r\nEMAIL;HOME:a@b.com\r\nORG:Acme;Dev\r\nTITLE:CTO\r\nBDAY:1990-01-31\r\nEND:VCARD\r\n";
    // 2. 3.0 grouped Apple + folded + photo b64 + escaped
    String png = Base64.getEncoder().encodeToString(new byte[]{1,2,3,4,5,6,7,8,9,10,11,12,13,14,15});
    String v30 = "BEGIN:VCARD\nVERSION:3.0\nN:Doe;John;Q;Dr;Jr\nFN:John Doe\nitem1.TEL;type=pref:+972 50-765-4321\nitem1.X-ABLabel:_$!<Mobile>!$_\nitem2.EMAIL;type=INTERNET;type=WORK:j@x.org\nitem2.X-ABLabel:Boss\nADR;TYPE=HOME:;;1 Main St\\, Apt 2;Tel Aviv;;12345;Israel\nNOTE:line1\\nline2 with\n  fold\nBDAY:--0214\nPHOTO;ENCODING=b;TYPE=JPEG:" + png.substring(0,8) + "\n " + png.substring(8) + "\nURL:http://x.com\nX-ANDROID-CUSTOM:vnd.android.cursor.item/nickname;Johnny;1;;;;;;;;;;;;\nX-SKYPE:johnd\nEND:VCARD\n";
    // 3. v4 data uri, two cards, no trailing newline
    String v40 = "BEGIN:VCARD\r\nVERSION:4.0\r\nFN:Only Name\r\nTEL;TYPE=\"work,voice\";PREF=1:tel:+1-212-555-0100\r\nPHOTO:data:image/jpeg;base64," + png + "\r\nEND:VCARD\r\nBEGIN:VCARD\r\nVERSION:4.0\r\nFN:Second\r\nEND:VCARD";
    VCardParser.PhotoFilter pf = raw -> raw;
    List<VCardParser.Card> l = new VCardParser(pf).parse(v21.getBytes("UTF-8"));
    chk(l.size()==1,"v21 count");
    VCardParser.Card c=l.get(0);
    chk(c.family.equals("כהן")&&c.given.equals("משה"),"v21 QP hebrew name: "+c.family+" "+c.given);
    chk(c.fn.equals("משה כהן"),"fn");
    chk(c.phones.size()==2 && c.phones.get(1).types.contains("FAX")&&c.phones.get(1).types.contains("WORK"),"phone types");
    chk(c.note.equals("שורה אחת\nשורה 2"),"QP soft-break note: "+c.note.replace("\n","|"));
    chk(c.orgs.size()==1&&c.orgs.get(0).company.equals("Acme")&&c.orgs.get(0).dept.equals("Dev")&&c.orgs.get(0).title.equals("CTO"),"org+title");
    chk("1990-01-31".equals(c.birthday),"bday");
    l = new VCardParser(pf).parse(v30.getBytes("UTF-8"));
    chk(l.size()==1,"v30 count"); c=l.get(0);
    chk(c.prefix.equals("Dr")&&c.suffix.equals("Jr")&&c.middle.equals("Q"),"name parts");
    chk(c.phones.get(0).label.equals("Mobile")&&c.phones.get(0).primary,"group label+pref");
    chk("Boss".equals(c.emails.get(0).label),"email label");
    chk(c.addrs.get(0).street.equals("1 Main St, Apt 2")&&c.addrs.get(0).city.equals("Tel Aviv")&&c.addrs.get(0).country.equals("Israel"),"addr escaped comma");
    chk(c.note.equals("line1\nline2 withfold")||c.note.equals("line1\nline2 with fold"),"folded note: "+c.note.replace("\n","|"));
    chk("--02-14".equals(c.birthday),"bday no year "+c.birthday);
    chk(c.photo!=null&&c.photo.length==15&&c.photo[14]==15,"photo b64 folded");
    chk(c.custom.size()==1&&c.custom.get(0)[0].endsWith("nickname")&&c.custom.get(0)[1].equals("Johnny"),"android custom");
    chk(c.ims.size()==1&&c.ims.get(0).proto.equals("SKYPE"),"im");
    l = new VCardParser(pf).parse(v40.getBytes("UTF-8"));
    chk(l.size()==2,"v40 count "+l.size()); c=l.get(0);
    chk(c.phones.get(0).value.equals("+1-212-555-0100")&&c.phones.get(0).types.contains("WORK")&&c.phones.get(0).primary,"v4 tel uri+types");
    chk(c.photo!=null&&c.photo.length==15,"data uri photo");
    // 4. windows-1255 file (no BOM, invalid utf8)
    String w = "BEGIN:VCARD\r\nVERSION:2.1\r\nN:כהן;דוד\r\nFN:דוד כהן\r\nTEL:0501112222\r\nEND:VCARD\r\n";
    l = new VCardParser(pf).parse(w.getBytes(Charset.forName("windows-1255")));
    chk(l.size()==1&&l.get(0).fn.equals("דוד כהן"),"win-1255 file: "+(l.isEmpty()?"":l.get(0).fn));
    // 5. UTF-16 BOM + UTF-8 BOM
    byte[] u16 = ("\uFEFF"+w).getBytes("UTF-16LE"); 
    byte[] full = new byte[u16.length+0]; System.arraycopy(u16,0,full,0,u16.length);
    byte[] bom = new byte[]{(byte)0xFF,(byte)0xFE}; byte[] body=w.getBytes("UTF-16LE"); byte[] all=new byte[2+body.length]; System.arraycopy(bom,0,all,0,2); System.arraycopy(body,0,all,2,body.length);
    l = new VCardParser(pf).parse(all); chk(l.size()==1&&l.get(0).fn.equals("דוד כהן"),"utf16 bom");
    byte[] ub = ("\uFEFF"+w).getBytes("UTF-8"); l=new VCardParser(pf).parse(ub); chk(l.size()==1&&l.get(0).fn.equals("דוד כהן"),"utf8 bom");
    // 6. 2.1 unfolding keeps whitespace; empty/garbage
    l = new VCardParser(pf).parse("garbage\nBEGIN:VCARD\nVERSION:2.1\nFN:A\nNOTE:one\n two\nEND:VCARD\nBEGIN:VCARD\nEND:VCARD\n".getBytes("UTF-8"));
    chk(l.size()==1&&l.get(0).note.equals("one two"),"v21 fold keeps ws / empty card dropped: "+l.get(0).note);
    // 7. 2.1 base64 photo without indentation, ending blank line
    String p21 = "BEGIN:VCARD\r\nVERSION:2.1\r\nFN:P\r\nPHOTO;ENCODING=BASE64;JPEG:"+png.substring(0,8)+"\r\n"+png.substring(8)+"\r\n\r\nTEL:123456\r\nEND:VCARD\r\n";
    l = new VCardParser(pf).parse(p21.getBytes("UTF-8")); chk(l.size()==1&&l.get(0).photo!=null&&l.get(0).photo.length==15&&l.get(0).phones.size()==1,"v21 unindented base64");
    System.out.println("ALL OK");
  }
}