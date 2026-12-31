package offline.kings;

import java.io.*;

public class Check {
  static int n;

  static void ok(boolean b) {
    if (!b) throw new AssertionError("case " + (n + 1));
    n++;
  }

  static void ordered(Engine engine, String input, String... expected) throws Exception {
    Engine.Result result = engine.search(input, true, (i, t) -> {});
    ok(
        result.warnings.isEmpty()
            && result.count == expected.length
            && result.hits.size() == expected.length);
    for (int i = 0; i < expected.length; i++) {
      String[] pair = expected[i].split(">");
      Engine.Hit hit = result.hits.get(i);
      ok(pair[0].equals(hit.source) && pair[pair.length - 1].equals(hit.resolved));
    }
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
    Engine.Result r =
        engine.search("Ин. 1:99 Ин 3:18-16 Пс 50:1 Ааа 1:2 Ин. 3: Пс 151:1 Ин 3:16abc", true, p);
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
    for (String gap : new String[] {"", " ", "\u00a0", "\t"}) {
      ordered(engine, "Ин. 3:16, 1" + gap + "Ин. 4:8", "JHN 3:16", "1JN 4:8");
      ordered(engine, "Ин. 3:16, 1" + gap + "Кор. 13:4", "JHN 3:16", "1CO 13:4");
      ordered(engine, "Ин. 3:16, 2" + gap + "Ин. 1:6", "JHN 3:16", "2JN 1:6");
      ordered(engine, "Ин. 3:16, 3" + gap + "Ин. 1:4", "JHN 3:16", "3JN 1:4");
      ordered(engine, "Ин. 3:16, 3" + gap + "Цар. 1:1", "JHN 3:16", "1KI 1:1");
    }
    ordered(engine, "Ин. 3:16,17", "JHN 3:16", "JHN 3:17");
    ordered(
        engine,
        "Ин. 3:16, 1, 2-3,1Ин. 4:8–9;2 Ин. 1:6\n3Ин. 1:13, Пс. 50:3",
        "JHN 3:16",
        "JHN 3:1",
        "JHN 3:2",
        "JHN 3:3",
        "1JN 4:8",
        "1JN 4:9",
        "2JN 1:6",
        "3JN 1:13",
        "PSA 50:3>PSA 51:1");
    Engine.Result end = engine.search("3 Ин. 1:14-15", true, p);
    ok(end.count == 0 && end.warnings.size() == 2);
    System.out.println(n + " checks passed");
  }
}
