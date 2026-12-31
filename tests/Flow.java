package offline.kings;

import static android.provider.DocumentsContract.*;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.app.*;
import android.content.*;
import android.content.pm.ProviderInfo;
import android.database.*;
import android.net.Uri;
import android.os.*;
import android.provider.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class Flow {
  public static class Local extends ContentProvider {
    Map<String, File> files = new HashMap<>();
    int seq;

    public boolean onCreate() {
      files.put("example.txt", new File("tests/numbered.txt"));
      return true;
    }

    public String getType(Uri u) {
      return "text/plain";
    }

    public Uri insert(Uri u, ContentValues v) {
      assertEquals("text/plain", v.getAsString("mime_type"));
      String name = v.getAsString("_display_name");
      if (Build.VERSION.SDK_INT >= 29) {
        assertEquals("content://media/external_primary/file", u.toString());
        assertEquals("Documents/king's parser/", v.getAsString("relative_path"));
        assertEquals("1", v.getAsString("is_pending"));
      } else {
        assertTrue(v.getAsString("_data").endsWith(Main.DIR + name));
        assertTrue(new File(v.getAsString("_data")).getParentFile().isDirectory());
      }
      Uri result = ContentUris.withAppendedId(u, ++seq);
      files.put(result.getLastPathSegment(), new File(getContext().getCacheDir(), name));
      return result;
    }

    public int update(Uri u, ContentValues v, String sel, String[] args) {
      assertEquals("0", v.getAsString("is_pending"));
      return 1;
    }

    public int delete(Uri u, String sel, String[] args) {
      return files.remove(u.getLastPathSegment()).delete() ? 1 : 0;
    }

    public Cursor query(Uri u, String[] p, String sel, String[] args, String order) {
      MatrixCursor c = new MatrixCursor(p);
      File f = files.get(u.getLastPathSegment());
      if (f != null) {
        MatrixCursor.RowBuilder b = c.newRow();
        for (String k : p) b.add(k.equals("_size") ? f.length() : f.getName());
      }
      return c;
    }

    public ParcelFileDescriptor openFile(Uri u, String mode) throws FileNotFoundException {
      return ParcelFileDescriptor.open(
          files.get(u.getLastPathSegment()), ParcelFileDescriptor.parseMode(mode));
    }
  }

  @Test
  @Config(sdk = {28, 34})
  public void search() throws Exception {
    ProviderInfo info = new ProviderInfo();
    info.authority = "media";
    info.exported = true;
    info.grantUriPermissions = true;

    Local provider = new Local();
    provider.attachInfo(RuntimeEnvironment.getApplication(), info);
    ShadowContentResolver.registerProviderInternal("media", provider);
    Main a = Robolectric.buildActivity(Main.class).setup().get();
    assertFalse(a.search.isEnabled());
    a.choose.performClick();
    assertEquals(
        Intent.ACTION_OPEN_DOCUMENT,
        shadowOf(a).getNextStartedActivityForResult().intent.getAction());
    a.onActivityResult(1, -1, new Intent().setData(buildDocumentUri("media", "example.txt")));
    assertTrue(a.log.getText().toString(), a.search.isEnabled());
    if (Build.VERSION.SDK_INT < 29) {
      shadowOf(a.getApplication()).denyPermissions(Main.WRITE);
      assertNull(shadowOf(a).getLastRequestedPermission());
      a.search.performClick();
      assertEquals(Main.WRITE, shadowOf(a).getLastRequestedPermission().requestedPermissions[0]);
      assertEquals(
          "android.content.pm.action.REQUEST_PERMISSIONS",
          shadowOf(a).getNextStartedActivityForResult().intent.getAction());
      // Direct permission callbacks bypass Activity.dispatchActivityResult, which normally clears
      // this guard.
      org.robolectric.util.ReflectionHelpers.setField(a, "mHasCurrentPermissionsRequest", false);
      a.onRequestPermissionsResult(42, new String[] {Main.WRITE}, new int[] {-1});
      assertTrue(a.log.getText().toString().contains("denied"));
      assertEquals(1, provider.files.size());
      a.search.performClick();
      shadowOf(a.getApplication()).grantPermissions(Main.WRITE);
      assertEquals(
          "android.content.pm.action.REQUEST_PERMISSIONS",
          shadowOf(a).getNextStartedActivityForResult().intent.getAction());
      a.onRequestPermissionsResult(42, new String[] {Main.WRITE}, new int[] {0});
    } else {
      a.search.performClick();
      assertNull(shadowOf(a).getLastRequestedPermission());
    }
    assertNull(shadowOf(a).getNextStartedActivityForResult());
    for (int i = 0; i < 200 && a.busy; i++) {
      Thread.sleep(50);
      shadowOf(Looper.getMainLooper()).idle();
    }
    assertTrue(a.log.getText().toString(), a.status.getText().toString().contains("Done"));
    assertEquals(1, a.rows.getChildCount());
    assertTrue(a.log.getText().toString().contains("Saved 8"));
    String first =
        provider.files.keySet().stream().filter(k -> !k.equals("example.txt")).findFirst().get();
    byte[] original = java.nio.file.Files.readAllBytes(provider.files.get(first).toPath());
    assertTrue(new String(original, "UTF-8").contains("Psalm 51:1 Have mercy"));
    assertEquals(
        java.util.Arrays.asList(
            "John 3:16",
            "Psalm 23:1",
            "Psalm 51:1",
            "Psalm 10:1",
            "1 John 4:8",
            "1 Corinthians 13:4",
            "2 John 1:6",
            "3 John 1:4"),
        java.util.Arrays.stream(new String(original, "UTF-8").trim().split("\\n\\n"))
            .map(line -> line.substring(0, line.indexOf(" ", line.indexOf(":"))))
            .collect(java.util.stream.Collectors.toList()));
    a.search.performClick();
    for (int i = 0; i < 200 && a.busy; i++) {
      Thread.sleep(50);
      shadowOf(Looper.getMainLooper()).idle();
    }
    assertEquals(3, provider.files.size());
    assertArrayEquals(
        original, java.nio.file.Files.readAllBytes(provider.files.get(first).toPath()));
    Main b = Robolectric.buildActivity(Main.class).setup().get();
    assertEquals("2 files", b.total.getText().toString());
    LinearLayout row = (LinearLayout) b.rows.getChildAt(0);
    row.getChildAt(0).performClick();
    assertEquals(Intent.ACTION_VIEW, shadowOf(b).getNextStartedActivity().getAction());
    row.getChildAt(1).performClick();
    assertEquals(Intent.ACTION_CHOOSER, shadowOf(b).getNextStartedActivity().getAction());
    row.getChildAt(2).performClick();
    assertEquals(3, provider.files.size());
    ShadowAlertDialog.getLatestAlertDialog().getButton(-1).performClick();
    shadowOf(Looper.getMainLooper()).idle();
    assertEquals(2, provider.files.size());
    assertEquals("1 file", b.total.getText().toString());
  }
}
