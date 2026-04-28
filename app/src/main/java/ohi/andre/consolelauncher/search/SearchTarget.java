package ohi.andre.consolelauncher.search;

public class SearchTarget {

    public static final String QUERY_PLACEHOLDER = "{query}";

    public String appName;
    public String packageName;
    public String searchUrl;

    public SearchTarget(String appName, String packageName, String searchUrl) {
        this.appName = appName;
        this.packageName = packageName;
        this.searchUrl = searchUrl;
    }

    public boolean hasValidSearchTemplate() {
        if (searchUrl == null) {
            return false;
        }

        String trimmed = searchUrl.trim();
        return (trimmed.startsWith("http://") || trimmed.startsWith("https://"))
                && trimmed.contains(QUERY_PLACEHOLDER);
    }
}
