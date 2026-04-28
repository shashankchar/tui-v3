package ohi.andre.consolelauncher.search;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class SearchTargetStore {

    private static final String PREFS = "search_targets";
    private static final String KEY_TARGETS = "targets";
    private final SharedPreferences preferences;
    private final PackageManager packageManager;

    public SearchTargetStore(Context context) {
        this.preferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        this.packageManager = context.getPackageManager();
    }

    public List<SearchTarget> loadTargets() {
        String json = preferences.getString(KEY_TARGETS, null);
        if (json == null || json.trim().length() == 0) {
            List<SearchTarget> defaults = createDefaultTargets();
            saveTargets(defaults);
            return defaults;
        }

        List<SearchTarget> targets = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(json);
            for (int i = 0; i < array.length(); i++) {
                JSONObject object = array.getJSONObject(i);
                String packageName = object.optString("packageName");
                if (!isInstalled(packageName)) {
                    continue;
                }
                SearchTarget target = new SearchTarget(
                        object.optString("appName"),
                        packageName,
                        normalizeSearchTemplate(object.optString("searchUrl", ""))
                );
                targets.add(target);
            }
        } catch (Exception ignored) {
        }

        if (targets.isEmpty()) {
            targets = createDefaultTargets();
            saveTargets(targets);
        }

        return targets;
    }

    public void saveTargets(List<SearchTarget> targets) {
        JSONArray array = new JSONArray();
        for (SearchTarget target : targets) {
            JSONObject object = new JSONObject();
            try {
                object.put("appName", target.appName);
                object.put("packageName", target.packageName);
                object.put("searchUrl", normalizeSearchTemplate(target.searchUrl));
                array.put(object);
            } catch (Exception ignored) {
            }
        }

        preferences.edit().putString(KEY_TARGETS, array.toString()).apply();
    }

    private List<SearchTarget> createDefaultTargets() {
        List<SearchTarget> targets = new ArrayList<>();
        if (isInstalled("com.android.chrome")) {
            targets.add(new SearchTarget("Chrome", "com.android.chrome", "https://www.google.com/search?q={query}"));
        }
        if (isInstalled("com.google.android.youtube")) {
            targets.add(new SearchTarget("YouTube", "com.google.android.youtube", "https://www.youtube.com/results?search_query={query}"));
        }
        if (isInstalled("org.wikipedia")) {
            targets.add(new SearchTarget("Wikipedia", "org.wikipedia", "https://en.wikipedia.org/wiki/{query}"));
        }
        if (isInstalled("com.opera.browser")) {
            targets.add(new SearchTarget("Opera", "com.opera.browser", "https://www.google.com/search?q={query}"));
        }
        if (isInstalled("com.microsoft.emmx")) {
            targets.add(new SearchTarget("Edge", "com.microsoft.emmx", "https://www.bing.com/search?q={query}"));
        }
        return targets;
    }

    private String normalizeSearchTemplate(String value) {
        if (value == null) {
            return "";
        }

        String trimmed = value.trim();
        if (trimmed.length() == 0) {
            return "";
        }

        if ((trimmed.startsWith("http://") || trimmed.startsWith("https://"))
                && !trimmed.contains(SearchTarget.QUERY_PLACEHOLDER)) {
            return trimmed + SearchTarget.QUERY_PLACEHOLDER;
        }

        return trimmed;
    }

    private boolean isInstalled(String packageName) {
        try {
            packageManager.getPackageInfo(packageName, 0);
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }
}
