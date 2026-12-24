package com.azulejo;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.File;
import java.io.FileNotFoundException;

// entrega o APK compilado pro instalador do sistema (só leitura)
public class ProvedorApk extends ContentProvider {
	public static final Uri URI = Uri.parse("content://com.azulejo.apk/app.apk");
	public static File apk;

	@Override
	public boolean onCreate() {
		return true;
	}

	@Override
	public ParcelFileDescriptor openFile(Uri uri, String modo) throws FileNotFoundException {
		if(apk == null || !"r".equals(modo)) throw new FileNotFoundException(uri.toString());
		return ParcelFileDescriptor.open(apk, ParcelFileDescriptor.MODE_READ_ONLY);
	}

	@Override
	public String getType(Uri uri) {
		return "application/vnd.android.package-archive";
	}

	@Override
	public Cursor query(Uri uri, String[] colunas, String selecao, String[] args, String ordem) {
		if(apk == null) return null;
		final MatrixCursor c = new MatrixCursor(new String[] {OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE});
		c.addRow(new Object[] {apk.getName(), apk.length()});
		return c;
	}

	@Override
	public Uri insert(Uri uri, ContentValues valores) {
		return null;
	}

	@Override
	public int delete(Uri uri, String selecao, String[] args) {
		return 0;
	}

	@Override
	public int update(Uri uri, ContentValues valores, String selecao, String[] args) {
		return 0;
	}
}
