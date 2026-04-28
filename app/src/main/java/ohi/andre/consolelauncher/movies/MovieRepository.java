package ohi.andre.consolelauncher.movies;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import ohi.andre.consolelauncher.BuildConfig;

public class MovieRepository {

    private static final long REFRESH_INTERVAL_MS = 60L * 60L * 1000L;
    private static final String DISCOVER_URL =
            "https://api.themoviedb.org/3/discover/movie" +
                    "?include_adult=false" +
                    "&include_video=false" +
                    "&language=en-US" +
                    "&page=1" +
                    "&primary_release_date.gte=1970-01-01" +
                    "&primary_release_date.lte=2015-12-31" +
                    "&sort_by=vote_average.desc" +
                    "&vote_average.gte=7.5" +
                    "&vote_count.gte=500";
    private static final Set<Integer> BLOCKED_GENRES = new HashSet<>(Arrays.asList(28, 12, 14));
    private static final Set<Integer> PREFERRED_GENRES = new HashSet<>(Arrays.asList(18, 9648, 10749, 36));

    private final MovieCache cache;
    private final OkHttpClient client;

    public MovieRepository(Context context) {
        this.cache = new MovieCache(context);
        this.client = new OkHttpClient();
    }

    public List<MovieItem> loadCachedMovies() {
        return cache.loadMovies();
    }

    public List<MovieItem> loadStartupMovies() {
        List<MovieItem> cached = loadCachedMovies();
        if (!cached.isEmpty()) {
            return cached;
        }

        List<MovieItem> curated = selectFive(new ArrayList<>(curatedMovies()), cache.loadPreviousIds());
        if (curated.size() == 5) {
            cache.saveMovies(curated);
        }
        return curated;
    }

    public boolean shouldRefresh() {
        return System.currentTimeMillis() - cache.getLastRefresh() >= REFRESH_INTERVAL_MS;
    }

    public List<MovieItem> refreshMovies() {
        List<MovieItem> pool = new ArrayList<>();
        pool.addAll(fetchRemoteMovies());
        pool.addAll(curatedMovies());

        LinkedHashMap<Integer, MovieItem> deduped = new LinkedHashMap<>();
        for (MovieItem movie : pool) {
            deduped.put(movie.id, movie);
        }

        List<MovieItem> selected = selectFive(new ArrayList<>(deduped.values()), cache.loadPreviousIds());
        if (selected.size() == 5) {
            cache.saveMovies(selected);
        }
        return selected;
    }

    private List<MovieItem> fetchRemoteMovies() {
        if (BuildConfig.TMDB_ACCESS_TOKEN == null || BuildConfig.TMDB_ACCESS_TOKEN.trim().length() == 0) {
            return new ArrayList<>();
        }

        Request request = new Request.Builder()
                .url(DISCOVER_URL)
                .header("accept", "application/json")
                .header("Authorization", "Bearer " + BuildConfig.TMDB_ACCESS_TOKEN)
                .get()
                .build();

        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful() || response.body() == null) {
                return new ArrayList<>();
            }

            JSONObject root = new JSONObject(response.body().string());
            JSONArray results = root.optJSONArray("results");
            if (results == null) {
                return new ArrayList<>();
            }

            List<MovieItem> filtered = new ArrayList<>();
            for (int i = 0; i < results.length(); i++) {
                JSONObject movie = results.optJSONObject(i);
                if (movie == null) {
                    continue;
                }

                JSONArray genres = movie.optJSONArray("genre_ids");
                if (genres == null || !passesGenreFilter(genres)) {
                    continue;
                }

                String title = movie.optString("title");
                if (isCommercialHeavy(title)) {
                    continue;
                }

                double rating = movie.optDouble("vote_average", 0d);
                String releaseDate = movie.optString("release_date", "");
                int year = releaseDate.length() >= 4 ? Integer.parseInt(releaseDate.substring(0, 4)) : 0;

                filtered.add(new MovieItem(
                        movie.optInt("id"),
                        title,
                        movie.optString("poster_path", ""),
                        rating,
                        year
                ));
            }

            Collections.sort(filtered, (left, right) -> Double.compare(score(right), score(left)));
            return filtered;
        } catch (Exception ignored) {
            return new ArrayList<>();
        }
    }

    private boolean passesGenreFilter(JSONArray genres) {
        boolean hasPreferred = false;
        for (int i = 0; i < genres.length(); i++) {
            int genre = genres.optInt(i);
            if (BLOCKED_GENRES.contains(genre)) {
                return false;
            }
            if (PREFERRED_GENRES.contains(genre)) {
                hasPreferred = true;
            }
        }
        return hasPreferred;
    }

    private double score(MovieItem movie) {
        double score = movie.rating;
        String lower = movie.title.toLowerCase(Locale.US);
        if (lower.contains("stalker") || lower.contains("taxi driver") || lower.contains("there will be blood")) {
            score += 2;
        }
        return score;
    }

    private boolean isCommercialHeavy(String title) {
        String lower = title.toLowerCase(Locale.US);
        String[] blockedTitles = {
                "avengers", "batman", "superman", "spider-man", "captain america",
                "iron man", "x-men", "star wars", "transformers", "mission: impossible",
                "fast & furious", "jurassic", "pirates of the caribbean", "harry potter",
                "lord of the rings", "hobbit"
        };

        for (String blocked : blockedTitles) {
            if (lower.contains(blocked)) {
                return true;
            }
        }
        return false;
    }

    private List<MovieItem> selectFive(List<MovieItem> pool, Set<String> previousIds) {
        List<MovieItem> preferred = new ArrayList<>();
        List<MovieItem> fallback = new ArrayList<>();

        for (MovieItem movie : pool) {
            if (previousIds.contains(String.valueOf(movie.id))) {
                fallback.add(movie);
            } else {
                preferred.add(movie);
            }
        }

        Collections.shuffle(preferred);
        Collections.shuffle(fallback);

        List<MovieItem> selected = new ArrayList<>();
        for (MovieItem movie : preferred) {
            if (selected.size() == 5) {
                break;
            }
            selected.add(movie);
        }
        for (MovieItem movie : fallback) {
            if (selected.size() == 5) {
                break;
            }
            selected.add(movie);
        }
        return selected;
    }

    private List<MovieItem> curatedMovies() {
        return Arrays.asList(
                new MovieItem(7345, "There Will Be Blood", "/fa0RDkAlCec0STeMNAhPaF89q6U.jpg", 8.1, 2007),
                new MovieItem(103, "Taxi Driver", "/ekstpH614fwDX8DUln1a2Opz0N8.jpg", 8.1, 1976),
                new MovieItem(1398, "Stalker", "/6N0g1M6csm3fP6W4Y6j8I3Q0a9F.jpg", 8.1, 1979),
                new MovieItem(510, "One Flew Over the Cuckoo's Nest", "/3jcbDmRFiQ83drXNOvRDeKHxS0C.jpg", 8.4, 1975),
                new MovieItem(500, "Reservoir Dogs", "/xi8Iu6qyTfyZVDVy60raIOYJJmk.jpg", 8.1, 1992),
                new MovieItem(1124, "The Prestige", "/bdN3gXuIZYaJP7ftKK2sU0nPtEA.jpg", 8.2, 2006),
                new MovieItem(42269, "Winter Sleep", "/hQHVjOe0yR8wXwOlD1V5k1ZArYx.jpg", 8.0, 2014),
                new MovieItem(311, "Once Upon a Time in America", "/i0enkzsL5dPeneWnjl1fCWm6L7k.jpg", 8.4, 1984),
                new MovieItem(598, "City of God", "/k7eYdWvhYQyRQoU2TB2A2Xu2TfD.jpg", 8.4, 2002),
                new MovieItem(244786, "Whiplash", "/7fn624j5lj3xTme2SgiLCeuedmO.jpg", 8.5, 2014)
        );
    }
}
