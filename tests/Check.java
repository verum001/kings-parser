package offline.kings;

import java.io.*;

public class Check {
  static int n;

  static void ok(boolean b) {
    if (!b) throw new AssertionError("case " + (n + 1));
    n++;
  }

  public static void main(String[] args) throws Exception {
    Engine engine = new Engine(s -> new FileInputStream("assets/" + s));
    Engine.Progress p = (i, t) -> {};
    for (String ext : new String[] {"txt", "doc", "docx"}) {
      String file = "tests/example." + ext;
      try (InputStream in = new FileInputStream(file)) {
        String text = Input.load(file, in);
        System.out.println(ext + " " + text.trim());
        Engine.Result r = engine.search(text, true, p);
        ok(r.count == 4 && r.warnings.isEmpty());
        String[] expect = {
          "John 3:16 For God so loved",
          "Psalm 23:1 The LORD is my shepherd",
          "Psalm 51:1 Have mercy",
          "Psalm 10:1 Why standest"
        };
        for (String line : expect) ok(r.output.toString().contains(line));
      }
    }
    for (String encoding : new String[] {"UTF-8", "windows-1251", "UTF-16"}) {
      String s = "Иоанна 3:16–18,20; 1 Кор. 13:4-5; Ин. 3:16";
      String t = Input.load("x.txt", new ByteArrayInputStream(s.getBytes(encoding)));
      ok(s.equals(t));
      Engine.Result r = engine.search(t, true, p);
      ok(r.count == 6 && r.duplicates == 1);
      ok(engine.search(t, false, p).count == 7);
    }
    Engine.Result r = engine.search("Ин. 1:99 Ин 3:18-16 Пс 50:1 Ааа 1:2 Ин. 3: Пс 151:1 Ин 3:16abc", true, p);
    ok(r.count == 0 && r.warnings.size() == 7);
    ok(engine.search("Ибо так возлюбил Бог мир", true, p).count == 0);
    ok(engine.search("Быт. 1:1; Матфея 5:3; 1Ин. 1:9; Рим. 8:28; Псалом 22:1", true, p).count == 5);
    for (String ext : new String[] {"doc", "docx", "pdf"}) {
      try {
        Input.load("x." + ext, new ByteArrayInputStream(new byte[8]));
        throw new AssertionError();
      } catch (IOException expected) {
        ok(true);
      }
    }
    System.out.println(n + " checks passed");
  }
}
