package io.github.sumyabazar1.weather;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.SystemClock;
import android.util.Log;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * The weather now for the Clean Your TV launcher's line under the clock (its weather_line key; contract in
 * docs/modules.md). Read only, one row: the temperature in the page's unit, the sky in words, the city and when it
 * was read. Nothing private: the provider is exported without a permission, so it holds only what Home shows.
 *
 * <p>No background service: a query that finds the reading older than {@link Forecast#REFRESH_MS} fetches once on
 * a thread (at most every {@link Forecast#RETRY_MS} after a failure) and calls notifyChange when it lands. The
 * launcher queries only while Home is on screen, so nothing is fetched while the TV is in use for something else.
 */
public final class NowProvider extends ContentProvider {
    static final String AUTHORITY = "io.github.sumyabazar1.weather.now";
    static final Uri URI = Uri.parse("content://" + AUTHORITY + "/now");
    static final String[] COLUMNS = {"temperature", "unit", "sky", "place", "updated_ms"};
    private static final String TAG = "WeatherNow";
    private static final AtomicBoolean fetching = new AtomicBoolean();
    private static volatile long lastTry;

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        if (!"now".equals(uri.getLastPathSegment())) return null;
        Context ctx = getContext();
        if (ctx == null) return null;
        MatrixCursor out = new MatrixCursor(COLUMNS);
        out.setNotificationUri(ctx.getContentResolver(), URI);
        SharedPreferences place = ctx.getSharedPreferences("place", Context.MODE_PRIVATE);
        if (!place.contains("lat") || !place.contains("lon")) return out;   // no city chosen yet
        long lat = place.getLong("lat", 0);
        long lon = place.getLong("lon", 0);
        SharedPreferences cache = ctx.getSharedPreferences("now", Context.MODE_PRIVATE);
        boolean samePlace = cache.getLong("lat", 1) == lat && cache.getLong("lon", 1) == lon;
        long updated = samePlace ? cache.getLong("ms", 0) : 0;
        if (System.currentTimeMillis() - updated > Forecast.REFRESH_MS) {
            refresh(ctx.getApplicationContext(), lat, lon);
        }
        if (updated > 0) {
            SharedPreferences options = ctx.getSharedPreferences("options", Context.MODE_PRIVATE);
            boolean fahrenheit = options.getBoolean("fahrenheit",
                    "f".equalsIgnoreCase(ctx.getString(R.string.temperature_unit).trim()));
            double tempC = Double.longBitsToDouble(cache.getLong("temp", 0));
            int code = cache.getInt("code", 3);
            boolean day = cache.getBoolean("day", true);
            out.addRow(new Object[] {Forecast.degrees(tempC, fahrenheit), fahrenheit ? "F" : "C",
                    ctx.getString(Forecast.sky(code, day)), place.getString("name", ""), updated});
        }
        return out;
    }

    /** One fetch at a time, and none within {@link Forecast#RETRY_MS} of the last try. */
    private static void refresh(Context app, long latBits, long lonBits) {
        long now = SystemClock.elapsedRealtime();
        if (lastTry != 0 && now - lastTry < Forecast.RETRY_MS) return;
        if (!fetching.compareAndSet(false, true)) return;
        lastTry = now;
        new Thread(() -> {
            try {
                Forecast.Now n = Forecast.now(Double.longBitsToDouble(latBits), Double.longBitsToDouble(lonBits));
                app.getSharedPreferences("now", Context.MODE_PRIVATE).edit()
                        .putLong("ms", System.currentTimeMillis())
                        .putLong("temp", Double.doubleToRawLongBits(n.tempC))
                        .putInt("code", n.code)
                        .putBoolean("day", n.day)
                        .putLong("lat", latBits)
                        .putLong("lon", lonBits)
                        .commit();
                app.getContentResolver().notifyChange(URI, null);
            } catch (Exception e) {
                Log.w(TAG, "weather now not read: " + e);
            } finally {
                fetching.set(false);
            }
        }, "weather-now").start();
    }

    @Override
    public String getType(Uri uri) {
        return null;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        throw new UnsupportedOperationException("read only");
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        throw new UnsupportedOperationException("read only");
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        throw new UnsupportedOperationException("read only");
    }
}
