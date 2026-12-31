package offline.kings;

import java.io.*;
import java.util.*;
import java.util.regex.*;

final class Engine {
  interface Files {
    InputStream open(String name) throws IOException;
  }

  interface Progress {
    void step(int n, String message);
  }

  interface Parser {
    void parse(String input, Result r) throws IOException;
  }

  interface Corpus {
    Map<String, String> lookup(Set<String> refs) throws IOException;
  }

  interface Versification {
    Map<String, String> resolve(Set<String> refs) throws IOException;
  }

  static final class Table implements Corpus, Versification {
    final Files files;
    final String name;

    Table(Files f, String n) {
      files = f;
      name = n;
    }

    public Map<String, String> resolve(Set<String> refs) throws IOException {
      return lookup(refs);
    }

    public Map<String, String> lookup(Set<String> refs) throws IOException {
      Map<String, String> out = new HashMap<>();
      try (BufferedReader br = reader(files, name)) {
        String line;
        while ((line = br.readLine()) != null) {
          int i = line.indexOf('\t');
          String id = line.substring(0, i);
          if (refs.contains(id)) out.put(id, line.substring(i + 1));
        }
      }
      return out;
    }
  }

  static BufferedReader reader(Files f, String n) throws IOException {
    return new BufferedReader(new InputStreamReader(f.open(n), "UTF-8"));
  }

  static class Hit {
    final String raw, source;
    String resolved;

    Hit(String raw, String key) {
      this.raw = raw;
      source = key;
    }
  }

  static class Result {
    List<Hit> hits = new ArrayList<>();
    List<String> warnings = new ArrayList<>();
    StringBuilder output = new StringBuilder();
    int count, duplicates;

    void check() throws IOException {
      if (hits.size() + warnings.size() > 10000)
        throw new IOException("Too many references. Split this document.");
    }
  }

  static class Russian implements Parser {
    final Map<String, String> names = new HashMap<>();

    Russian(Files f) throws IOException {
      try (BufferedReader br = reader(f, "books.txt")) {
        String s;
        while ((s = br.readLine()) != null) {
          String[] a = s.split(" ");
          for (int i = 1; i < a.length; i++) names.put(a[i], a[0]);
        }
      }
    }

    // A digit before a book and chapter starts the next reference, even without a space.
    static final String nextBook =
        "(?![1-4][ \\t]*+[а-яёa-z]{1,28}+\\.?[ \\t]*+[0-9]++[ \\t]*+[:：])";
    static final Pattern ref =
        Pattern.compile(
            "(?<![а-яёa-z0-9])((?:[0-9][ \\t]*+)?+[а-яёa-z]{1,28}+)(?:\\.)?[ \\t]*+([0-9]++)[ \\t]*+[:：][ \\t]*+([0-9]*+(?:[ \\t]*+[-–—−][ \\t]*+[0-9]*+)?(?:[ \\t]*+,[ \\t]*+"
                + nextBook
                + "[0-9]++(?:[ \\t]*+[-–—−][ \\t]*+[0-9]*+)?)*)");

    public void parse(String input, Result r) throws IOException {
      String s =
          input
              .toLowerCase(Locale.ROOT)
              .replace('\u00a0', ' ')
              .replaceAll("иисус(?:а)? +навин(?:а)?", "ииснав")
              .replaceAll("песнь +песней", "песньпесней");
      Matcher m = ref.matcher(s);
      while (m.find()) {
        String book = names.get(m.group(1).replaceAll("[ \\t]", ""));
        String raw = m.group().trim();
        if (raw.length() > 300)
          throw new IOException("Reference too long. Split long verse lists.");
        int start = r.hits.size();
        try {
          if (book == null
              || m.end() < s.length()
                  && (":-–—−".indexOf(s.charAt(m.end())) >= 0
                      || Character.isLetter(s.charAt(m.end())))) throw new NumberFormatException();
          int c = Integer.parseInt(m.group(2));
          for (String part : m.group(3).replaceAll("[ \\t]", "").split(",", -1)) {
            String[] span = part.split("[-–—−]", -1);
            int a = Integer.parseInt(span[0]), b = span.length == 1 ? a : Integer.parseInt(span[1]);
            if (c < 1 || c > 151 || a < 1 || a > b || b > 176) throw new NumberFormatException();
            for (int v = a; v <= b; v++) {
              r.hits.add(new Hit(raw, book + " " + c + ":" + v));
              r.check();
            }
          }
        } catch (NumberFormatException e) {
          r.hits.subList(start, r.hits.size()).clear();
          r.warnings.add("Unknown or malformed: " + raw);
        }
        r.check();
      }
    }
  }

  final Parser parser;
  final Corpus source, target;
  final Versification mapping;

  Engine(Files files) throws IOException {
    parser = new Russian(files);
    source = new Table(files, "rst.tsv");
    mapping = new Table(files, "map.tsv");
    target = new Table(files, "kjv.tsv");
  }

  Result search(String text, boolean unique, Progress p) throws IOException {
    Result r = new Result();
    p.step(1, "Reading explicit references");
    parser.parse(text, r);
    if (r.hits.isEmpty()) return r;
    Set<String> keys = new HashSet<>();
    for (Hit h : r.hits) keys.add(h.source);
    p.step(2, "Checking " + keys.size() + " RST references");
    Map<String, String> present = source.lookup(keys);
    p.step(3, "Converting verse numbers");
    Map<String, String> map = mapping.resolve(present.keySet());
    p.step(4, "Looking up KJV text");
    Map<String, String> verses = target.lookup(new HashSet<>(map.values()));
    Set<String> seen = new HashSet<>();
    for (Hit h : r.hits) {
      h.resolved = map.get(h.source);
      String verse = verses.get(h.resolved);
      if (verse == null) {
        r.warnings.add(
            h.source + (present.containsKey(h.source) ? " • check numbering" : " • missing"));
        continue;
      }
      if (unique && !seen.add(h.resolved)) {
        r.duplicates++;
        continue;
      }
      r.output.append(verse.replace('\t', ' ')).append("\n\n");
      r.count++;
      if (r.output.length() > 4000000)
        throw new IOException("Output too large. Split this document.");
    }
    return r;
  }
}
