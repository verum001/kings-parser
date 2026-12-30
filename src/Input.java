package offline.kings;

import java.io.*;
import java.nio.*;
import java.nio.charset.*;
import java.util.*;
import java.util.zip.*;
import javax.xml.parsers.*;
import org.xml.sax.*;
import org.xml.sax.helpers.DefaultHandler;

final class Input {
  static final int LIMIT = 8 * 1024 * 1024;

  static byte[] read(InputStream in, int max) throws IOException {
    ByteArrayOutputStream b = new ByteArrayOutputStream();
    byte[] buf = new byte[16384];
    for (int n; (n = in.read(buf)) != -1; ) {
      if (b.size() + n > max) throw new IOException("File too large. Split the document.");
      b.write(buf, 0, n);
    }
    return b.toByteArray();
  }

  static String load(String name, InputStream in) throws Exception {
    String n = name.toLowerCase(Locale.ROOT);
    byte[] b = read(in, LIMIT);
    String s;
    if (n.endsWith(".txt")) {
      if (b.length >= 2 && ((b[0] == -1 && b[1] == -2) || (b[0] == -2 && b[1] == -1)))
        s = decode(b, "UTF-16");
      else
        try {
          s = decode(b, "UTF-8");
        } catch (CharacterCodingException e) {
          s = decode(b, "windows-1251");
        }
      if (s.indexOf(0) >= 0) throw new IOException("Save TXT as UTF-8 or UTF-16 with BOM.");
    } else if (n.endsWith(".docx")) s = xml(b);
    else if (n.endsWith(".doc")) {
      try {
        s = new Binary(b).text();
      } catch (Exception e) {
        throw new IOException("Unsupported, encrypted or damaged DOC. Save as DOCX or UTF-8 TXT.");
      }
    } else throw new IOException("Choose a TXT, DOC or DOCX file.");
    if (s.length() > 1500000)
      throw new IOException("Split text into files under 1.5 million characters.");
    return s;
  }

  static String decode(byte[] b, String charset) throws IOException {
    return Charset.forName(charset).newDecoder().decode(ByteBuffer.wrap(b)).toString();
  }

  static String xml(byte[] b) throws Exception {
    try (ZipInputStream z = new ZipInputStream(new ByteArrayInputStream(b))) {
      int remaining = LIMIT, entries = 0;
      for (ZipEntry e; (e = z.getNextEntry()) != null; ) {
        if (++entries > 1024) throw new IOException("Too many parts in DOCX.");
        byte[] data = read(z, remaining);
        remaining -= data.length;
        if (!e.getName().equals("word/document.xml")) continue;
        SAXParserFactory f = SAXParserFactory.newInstance();
        f.setNamespaceAware(true);
        XMLReader reader = f.newSAXParser().getXMLReader();
        final StringBuilder t = new StringBuilder();
        reader.setEntityResolver(
            (pub, sys) -> {
              throw new SAXException("External entity blocked");
            });
        DefaultHandler h =
            new DefaultHandler() {
              boolean text;

              public void startDTD(String n, String pub, String sys) throws SAXException {
                throw new SAXException("DTD blocked");
              }

              public void startElement(String uri, String local, String q, Attributes a) {
                text = local.equals("t");
                if (local.equals("p") || local.equals("br") || local.equals("tab")) t.append(' ');
              }

              public void endElement(String uri, String local, String q) {
                text = false;
              }

              public void characters(char[] ch, int start, int len) {
                if (text) t.append(ch, start, len);
              }
            };
        reader.setContentHandler(h);
        String doc =
            data.length >= 2 && (data[0] == -1 || data[0] == -2)
                ? decode(data, "UTF-16")
                : decode(data, "UTF-8");
        if (doc.contains("<!DOCTYPE") || doc.indexOf(0) >= 0)
          throw new IOException("Unsupported DOCX XML.");
        reader.parse(new InputSource(new StringReader(doc)));
        return t.toString();
      }
    } catch (SAXException ex) {
      throw new IOException("Invalid Word document XML.");
    }
    throw new IOException("Missing DOCX text. Save an unencrypted Word document.");
  }

  // Word 97–2003 compound files, sector size 512. Walk only declared streams.
  static class Binary {
    byte[] file, mini;
    int[] fat, small;
    Map<String, Integer> entries = new HashMap<>();
    byte[] dir;

    static int i(byte[] b, int p) {
      return ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).getInt(p);
    }

    static int u(byte[] b, int p) {
      return i(b, p) & 65535;
    }

    static void require(boolean ok) throws IOException {
      if (!ok) throw new IOException();
    }

    int[] table(byte[] b) {
      int[] t = new int[b.length / 4];
      for (int j = 0; j < t.length; j++) t[j] = i(b, j * 4);
      return t;
    }

    Binary(byte[] b) throws Exception {
      file = b;
      require(i(b, 0) == 0xe011cfd0 && i(b, 4) == 0xe11ab1a1 && u(b, 30) == 9 && u(b, 32) == 6);
      int n = i(b, 44);
      require(n > 0 && n <= 109);
      byte[] sectors = new byte[n * 512];
      for (int j = 0; j < n; j++) {
        int sector = i(b, 76 + j * 4);
        require(sector >= 0 && sector < b.length / 512 - 1);
        System.arraycopy(b, (sector + 1) * 512, sectors, j * 512, 512);
      }
      fat = table(sectors);
      dir = chain(i(b, 48), -1, false);
      for (int off = 0; off + 128 <= dir.length; off += 128) {
        int len = u(dir, off + 64);
        if (len >= 2 && len <= 64) entries.put(new String(dir, off, len - 2, "UTF-16LE"), off);
      }
      if (i(b, 64) > 0) {
        small = table(chain(i(b, 60), -1, false));
        mini = chain(i(dir, 116), i(dir, 120), false);
      }
    }

    byte[] chain(int id, int size, boolean tiny) throws IOException {
      int[] next = tiny ? small : fat;
      byte[] data = tiny ? mini : file;
      int unit = tiny ? 64 : 512;
      require(size >= -1 && size <= LIMIT);
      ByteArrayOutputStream out = new ByteArrayOutputStream();
      BitSet seen = new BitSet();
      while (id != -2 && (size == -1 || out.size() < size)) {
        require(id >= 0 && id < next.length && !seen.get(id) && out.size() < LIMIT);
        seen.set(id);
        int pos = (id + (tiny ? 0 : 1)) * unit;
        out.write(data, pos, size == -1 ? unit : Math.min(unit, size - out.size()));
        id = next[id];
      }
      require(size == -1 || out.size() == size);
      return out.toByteArray();
    }

    byte[] stream(String name) throws IOException {
      int off = entries.get(name), size = i(dir, off + 120);
      require(size > 0);
      return chain(i(dir, off + 116), size, size < 4096);
    }

    String text() throws Exception {
      byte[] w = stream("WordDocument");
      int flags = u(w, 10);
      require(u(w, 0) == 0xa5ec && u(w, 2) >= 193 && (flags & 0x8100) == 0);
      byte[] t = stream((flags & 512) == 0 ? "0Table" : "1Table");
      int p = i(w, 418), remain = i(w, 76);
      require(remain > 0 && remain <= 1500000);
      while (t[p] == 1) p += 3 + u(t, p + 1);
      require(t[p] == 2);
      int len = i(t, p + 1), n = (len - 4) / 12;
      p += 5;
      require(n > 0 && n < 100000 && len == 12 * n + 4 && i(t, p) == 0);
      StringBuilder s = new StringBuilder();
      for (int j = 0; j < n && remain > 0; j++) {
        int count = Math.min(remain, i(t, p + 4 * j + 4) - i(t, p + 4 * j));
        require(count >= 0);
        int fc = i(t, p + 4 * (n + 1) + 8 * j + 2);
        boolean packed = (fc & 0x40000000) != 0;
        int pos = (fc & 0x3fffffff) / (packed ? 2 : 1);
        s.append(
            new String(w, pos, count * (packed ? 1 : 2), packed ? "windows-1251" : "UTF-16LE"));
        remain -= count;
      }
      require(remain == 0);
      return s.toString().replaceAll("[\\p{Cntrl}]", " ");
    }
  }
}
