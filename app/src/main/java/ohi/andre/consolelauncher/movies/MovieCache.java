package ohi.andre.consolelauncher.movies;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class MovieCache {

    private static final String PREFS = "movie_slider_cache";
    private static final String KEY_MOVIES = "movies";
    private static final String KEY_LAST_REFRESH = "last_refresh";
    private static final String KEY_PREVIOUS_IDS = "previous_ids";

    private final SharedPreferences preferences;

    public MovieCache(Context context) {
        preferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public List<MovieItem> loadMovies() {
        List<MovieItem> movies = new ArrayList<>();
        String raw = preferences.getString(KEY_MOVIES, null);
        if (raw == null || raw.length() == 0) {
            return movies;
        }

        try {
            JSONArray array = new JSONArray(raw);
            for (int i = 0; i < array.length(); i++) {
                JSONObject object = array.getJSONObject(i);
                movies.add(new MovieItem(
                        object.optInt("id"),
                        object.optString("title"),
                        object.optString("posterPath"),
                        object.optDouble("rating"),
                        object.optInt("year")
                ));
            }
        } catch (Exception ignored) {
        }

        return movies;
    }

    public void saveMovies(List<MovieItem> movies) {
        JSONArray array = new JSONArray();
        Set<String> ids = new HashSet<>();
        for (MovieItem movie : movies) {
            JSONObject object = new JSONObject();
            try {
                object.put("id", movie.id);
                object.put("title", movie.title);
                object.put("posterPath", movie.posterPath);
                object.put("rating", movie.rating);
                object.put("year", movie.year);
                array.put(object);
                ids.add(String.valueOf(movie.id));
            } catch (Exception ignored) {
            }
        }

        preferences.edit()
                .putString(KEY_MOVIES, array.toString())
                .putLong(KEY_LAST_REFRESH, System.currentTimeMillis())
                .putStringSet(KEY_PREVIOUS_IDS, ids)
                .apply();
    }

    public long getLastRefresh() {
        return preferences.getLong(KEY_LAST_REFRESH, 0L);
    }

    public Set<String> loadPreviousIds() {
        return new HashSet<>(preferences.getStringSet(KEY_PREVIOUS_IDS, new HashSet<>()));
    }
}
