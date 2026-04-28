package ohi.andre.consolelauncher.search;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.text.InputType;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.view.Gravity;
import android.view.MenuItem;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.PopupMenu;

import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

import ohi.andre.consolelauncher.managers.TerminalManager;

public class SearchTargetsController implements SearchTargetsAdapter.Listener {

    private final Activity activity;
    private final RecyclerView recyclerView;
    private final SearchTargetStore store;
    private final SearchTargetsAdapter adapter;
    private final List<SearchTarget> targets;
    private final PackageManager packageManager;
    private final TerminalManager terminalManager;

    private String selectedPackage;
    private ItemTouchHelper itemTouchHelper;
    private long lastTapTime;

    public SearchTargetsController(Activity activity, RecyclerView recyclerView, TerminalManager terminalManager) {
        this.activity = activity;
        this.recyclerView = recyclerView;
        this.terminalManager = terminalManager;
        this.store = new SearchTargetStore(activity);
        this.packageManager = activity.getPackageManager();
        this.targets = new ArrayList<>(store.loadTargets());
        this.selectedPackage = null;
        this.adapter = new SearchTargetsAdapter(activity, targets, this);

        recyclerView.setLayoutManager(new LinearLayoutManager(activity, LinearLayoutManager.HORIZONTAL, false));
        recyclerView.setAdapter(adapter);
        recyclerView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        recyclerView.setItemAnimator(null);

        ItemTouchHelper.SimpleCallback callback = new ItemTouchHelper.SimpleCallback(ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT, 0) {
            @Override
            public boolean onMove(RecyclerView recyclerView, RecyclerView.ViewHolder viewHolder, RecyclerView.ViewHolder target) {
                int from = viewHolder.getBindingAdapterPosition();
                int to = target.getBindingAdapterPosition();
                if (from < 0 || to < 0 || from >= targets.size() || to >= targets.size()) {
                    return false;
                }

                Collections.swap(targets, from, to);
                adapter.notifyItemMoved(from, to);
                persist();
                return true;
            }

            @Override
            public void onSwiped(RecyclerView.ViewHolder viewHolder, int direction) {
            }

            @Override
            public boolean isLongPressDragEnabled() {
                return false;
            }
        };

        itemTouchHelper = new ItemTouchHelper(callback);
        itemTouchHelper.attachToRecyclerView(recyclerView);

        adapter.setSelectedPackage(null);
    }

    @Override
    public void onTargetClicked(SearchTarget target) {
        String query = terminalManager.getInput() == null ? "" : terminalManager.getInput().trim();
        if (query.length() == 0) {
            return;
        }

        long now = System.currentTimeMillis();
        if (now - lastTapTime < 250) {
            return;
        }
        lastTapTime = now;

        selectedPackage = target.packageName;
        adapter.setSelectedPackage(selectedPackage);
        recyclerView.postDelayed(this::resetSelection, 160);

        if (launchTarget(target, query)) {
            terminalManager.setInput("");
            terminalManager.requestInputFocus();
        }
    }

    @Override
    public void onAddClicked() {
        List<ApplicationInfo> applications = new ArrayList<>(packageManager.getInstalledApplications(PackageManager.GET_META_DATA));
        List<ApplicationInfo> launchableApps = new ArrayList<>();
        for (ApplicationInfo app : applications) {
            if (packageManager.getLaunchIntentForPackage(app.packageName) == null) {
                continue;
            }
            if (containsPackage(app.packageName)) {
                continue;
            }
            launchableApps.add(app);
        }

        launchableApps.sort(Comparator.comparing(app -> packageManager.getApplicationLabel(app).toString(), String.CASE_INSENSITIVE_ORDER));

        ArrayAdapter<String> namesAdapter = new ArrayAdapter<>(activity, android.R.layout.simple_list_item_1);
        for (ApplicationInfo app : launchableApps) {
            namesAdapter.add(packageManager.getApplicationLabel(app).toString());
        }

        new AlertDialog.Builder(activity)
                .setTitle("Add target")
                .setAdapter(namesAdapter, (dialog, which) -> promptForSearchUrl(launchableApps.get(which)))
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    @Override
    public void onTargetLongPressed(View anchor, SearchTarget target, int position) {
        PopupMenu menu = new PopupMenu(activity, anchor, Gravity.END);
        menu.getMenu().add(0, 1, 0, "Remove");
        menu.getMenu().add(0, 2, 1, "Reorder");
        menu.setOnMenuItemClickListener(item -> onTargetMenuClicked(item, target, position));
        menu.show();
    }

    private boolean onTargetMenuClicked(MenuItem item, SearchTarget target, int position) {
        if (item.getItemId() == 1) {
            targets.remove(position);
            resetSelection();
            adapter.notifyDataSetChanged();
            persist();
            return true;
        }

        if (item.getItemId() == 2) {
            RecyclerView.ViewHolder holder = recyclerView.findViewHolderForAdapterPosition(position);
            if (holder != null) {
                itemTouchHelper.startDrag(holder);
            }
            return true;
        }

        return false;
    }

    private void promptForSearchUrl(ApplicationInfo app) {
        LinearLayout layout = new LinearLayout(activity);
        layout.setOrientation(LinearLayout.VERTICAL);
        int padding = (int) (activity.getResources().getDisplayMetrics().density * 20);
        layout.setPadding(padding, padding, padding, 0);

        EditText input = new EditText(activity);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        input.setHint("Enter Search Template (use {query})");
        input.setText(defaultUrlFor(app.packageName));
        layout.addView(input);

        TextView example = new TextView(activity);
        example.setText("Example: https://www.google.com/search?q={query}");
        int topPadding = (int) (activity.getResources().getDisplayMetrics().density * 8);
        example.setPadding(0, topPadding, 0, 0);
        layout.addView(example);

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle("Search Template")
                .setView(layout)
                .setPositiveButton("Save", null)
                .setNeutralButton("Use default", (unusedDialog, which) -> {
                    String template = defaultUrlFor(app.packageName);
                    SearchTarget target = new SearchTarget(
                            packageManager.getApplicationLabel(app).toString(),
                            app.packageName,
                            template
                    );
                    targets.add(target);
                    persist();
                    adapter.notifyDataSetChanged();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                    String template = input.getText().toString().trim();
                    if (!isValidTemplate(template)) {
                        input.setError("Search URL must include {query}");
                        return;
                    }

                    SearchTarget target = new SearchTarget(
                            packageManager.getApplicationLabel(app).toString(),
                            app.packageName,
                            template
                    );
                    targets.add(target);
                    persist();
                    adapter.notifyDataSetChanged();
                    dialog.dismiss();
                });
    }

    private boolean containsPackage(String packageName) {
        for (SearchTarget target : targets) {
            if (target.packageName.equals(packageName)) {
                return true;
            }
        }
        return false;
    }

    private void persist() {
        store.saveTargets(targets);
    }

    private String defaultUrlFor(String packageName) {
        if ("com.android.chrome".equals(packageName)) {
            return "https://www.google.com/search?q={query}";
        }
        if ("com.google.android.youtube".equals(packageName)) {
            return "https://www.youtube.com/results?search_query={query}";
        }
        if ("org.wikipedia".equals(packageName)) {
            return "https://en.wikipedia.org/wiki/{query}";
        }
        if ("com.opera.browser".equals(packageName)) {
            return "https://www.google.com/search?q={query}";
        }
        if ("com.microsoft.emmx".equals(packageName)) {
            return "https://www.bing.com/search?q={query}";
        }
        return "https://www.google.com/search?q={query}";
    }

    private boolean isValidTemplate(String template) {
        if (template == null) {
            return false;
        }

        String trimmed = template.trim();
        return (trimmed.startsWith("http://") || trimmed.startsWith("https://"))
                && trimmed.contains(SearchTarget.QUERY_PLACEHOLDER);
    }

    private boolean launchTarget(SearchTarget target, String query) {
        if (target.hasValidSearchTemplate()) {
            String encoded;
            try {
                encoded = URLEncoder.encode(query, "UTF-8");
            } catch (Exception e) {
                encoded = query;
            }

            String finalUrl = target.searchUrl.replace(SearchTarget.QUERY_PLACEHOLDER, encoded);
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(finalUrl));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            intent.setPackage(target.packageName);
            if (intent.resolveActivity(packageManager) == null) {
                intent.setPackage(null);
            }

            try {
                activity.startActivity(intent);
                return true;
            } catch (ActivityNotFoundException ignored) {
                try {
                    Intent fallbackIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(finalUrl));
                    fallbackIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    activity.startActivity(fallbackIntent);
                    return true;
                } catch (Exception fallbackException) {
                    return false;
                }
            }
        }
        return false;
    }

    private void resetSelection() {
        selectedPackage = null;
        adapter.setSelectedPackage(null);
    }
}
