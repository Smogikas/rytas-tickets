package lt.smogikas.rytas;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;

import java.io.File;
import java.io.FileNotFoundException;

/** Hands the two arena pictures (light / dark) to the home screen, which draws the big widget. */
public class MapFiles extends ContentProvider {
    static final String AUTHORITY = "lt.smogikas.rytas.map";

    static Uri uri(String file, long version) {
        return Uri.parse("content://" + AUTHORITY + "/" + file + "?v=" + version);
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        String name = uri.getLastPathSegment();
        for (String f : MapDraw.FILES) {
            if (f.equals(name)) {
                return ParcelFileDescriptor.open(new File(getContext().getFilesDir(), f), ParcelFileDescriptor.MODE_READ_ONLY);
            }
        }
        throw new FileNotFoundException(name);
    }

    @Override public String getType(Uri uri) { return "image/png"; }
    @Override public boolean onCreate() { return true; }
    @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) { return null; }
    @Override public Uri insert(Uri u, ContentValues v) { return null; }
    @Override public int delete(Uri u, String s, String[] a) { return 0; }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
}
