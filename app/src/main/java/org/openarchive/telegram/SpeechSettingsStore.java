package org.openarchive.telegram;

import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

/** One persisted snapshot shared by the chat and :speech processes.
 * SQLite transactions, rather than process-local SharedPreferences caches, are authoritative.
 */
final class SpeechSettingsStore extends SQLiteOpenHelper {
    private final Context context;
    private final String legacyName;

    static final class Snapshot {
        final String model, language;
        Snapshot(String model, String language) {
            this.model = validModel(model);
            this.language = SpeechLanguagePolicy.normalize(language);
        }
    }

    SpeechSettingsStore(Context context) {
        this(context, "speech_settings_v1.db", "speech_settings");
    }

    // Isolated database and legacy preferences for instrumentation tests.
    SpeechSettingsStore(Context context, String dbName, String legacyName) {
        super(context.getApplicationContext(), dbName, null, 1);
        this.context = context.getApplicationContext();
        this.legacyName = legacyName;
    }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE speech_settings (id INTEGER PRIMARY KEY CHECK(id=1), model TEXT, language TEXT NOT NULL)");
        SharedPreferences old = context.getSharedPreferences(legacyName, Context.MODE_PRIVATE);
        Snapshot migrated = new Snapshot(legacyString(old, "model", null), legacyString(old, "language", "ru"));
        ContentValues row = new ContentValues();
        row.put("id", 1);
        row.put("model", migrated.model);
        row.put("language", migrated.language);
        db.insertOrThrow("speech_settings", null, row);
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        throw new IllegalStateException("Unknown speech settings schema");
    }

    Snapshot read() {
        try (Cursor row = getReadableDatabase().query("speech_settings", new String[]{"model","language"},
                "id=1", null, null, null, null)) {
            if (!row.moveToFirst()) throw new IllegalStateException("Speech settings row missing");
            return new Snapshot(row.getString(0), row.getString(1));
        }
    }

    void setModel(String model) {
        String validated = validModel(model);
        if (model != null && validated == null) throw new IllegalArgumentException("Unknown speech model");
        ContentValues values = new ContentValues();
        values.put("model", validated);
        update(values);
    }

    void setLanguage(String language) {
        ContentValues values = new ContentValues();
        values.put("language", SpeechLanguagePolicy.normalize(language));
        update(values);
    }

    private void update(ContentValues values) {
        if (getWritableDatabase().update("speech_settings", values, "id=1", null) != 1)
            throw new IllegalStateException("Speech settings row missing");
    }

    private static String validModel(String key) {
        if (key == null) return null;
        try { return SpeechModelFiles.byKey(key).key; }
        catch (IllegalArgumentException unknown) { return null; }
    }

    private static String legacyString(SharedPreferences preferences, String key, String fallback) {
        try { return preferences.getString(key, fallback); }
        catch (ClassCastException invalid) { return fallback; }
    }
}
