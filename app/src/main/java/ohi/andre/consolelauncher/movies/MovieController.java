package ohi.andre.consolelauncher.movies;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.view.LayoutInflater;
import android.view.View;

import androidx.localbroadcastmanager.content.LocalBroadcastManager;
import androidx.viewpager2.widget.ViewPager2;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import ohi.andre.consolelauncher.tuils.Tuils;

public class MovieController {

    public static final String ACTION_MOVIES_TOGGLE = "ohi.andre.consolelauncher.movies.TOGGLE";
    public static final String ACTION_MOVIES_UPDATED = "ohi.andre.consolelauncher.movies.UPDATED";
    public static final String EXTRA_ENABLED = "enabled";

    private static final long INIT_DELAY_MS = 2500L;
    private static final long SLIDE_WAIT_MS = 2500L;

    private final Activity activity;
    private final View rootView;
    private final ViewPager2 viewPager;
    private final MovieRepository repository;
    private final MovieSliderAdapter adapter;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final android.os.Handler handler = new android.os.Handler();
    private final LocalBroadcastManager broadcastManager;

    private boolean started;
    private boolean enabled;

    private final Runnable delayedInitRunnable = this::loadCachedMovies;
    private final Runnable slideRunnable = new Runnable() {
        @Override
        public void run() {
            if (!enabled || !started || adapter.size() <= 1 || activity.isFinishing()) {
                return;
            }
            int next = (viewPager.getCurrentItem() + 1) % adapter.size();
            viewPager.setCurrentItem(next, true);
            handler.postDelayed(this, SLIDE_WAIT_MS);
        }
    };

    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String action = intent.getAction();
            if (ACTION_MOVIES_TOGGLE.equals(action)) {
                setEnabled(intent.getBooleanExtra(EXTRA_ENABLED, false));
            } else if (ACTION_MOVIES_UPDATED.equals(action)) {
                if (enabled) {
                    loadCachedMovies();
                }
            }
        }
    };

    public MovieController(Activity activity, View rootView, ViewPager2 viewPager) {
        this.activity = activity;
        this.rootView = rootView;
        this.viewPager = viewPager;
        this.repository = new MovieRepository(activity);
        this.adapter = new MovieSliderAdapter(LayoutInflater.from(activity), new MoviePosterLoader());
        this.broadcastManager = LocalBroadcastManager.getInstance(activity.getApplicationContext());
        this.viewPager.setAdapter(adapter);
        this.viewPager.setOffscreenPageLimit(1);
        this.viewPager.setVisibility(View.GONE);
        this.viewPager.setUserInputEnabled(false);
        this.viewPager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageScrollStateChanged(int state) {
                super.onPageScrollStateChanged(state);
                if (state == ViewPager2.SCROLL_STATE_IDLE) {
                    scheduleNextSlide();
                }
            }
        });
    }

    public void bind() {
        IntentFilter filter = new IntentFilter();
        filter.addAction(ACTION_MOVIES_TOGGLE);
        filter.addAction(ACTION_MOVIES_UPDATED);
        broadcastManager.registerReceiver(receiver, filter);
    }

    public void start() {
        if (started) {
            return;
        }
        started = true;
        rootView.post(() -> handler.postDelayed(() -> {
            if (!started) {
                return;
            }
            setEnabled(Prefs.isEnabled(activity));
        }, INIT_DELAY_MS));
    }

    public void stop() {
        started = false;
        handler.removeCallbacks(delayedInitRunnable);
        handler.removeCallbacks(slideRunnable);
    }

    public void destroy() {
        stop();
        try {
            broadcastManager.unregisterReceiver(receiver);
        } catch (Exception ignored) {
        }
        executor.shutdownNow();
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        if (!started) {
            return;
        }

        handler.removeCallbacks(delayedInitRunnable);
        handler.removeCallbacks(slideRunnable);

        if (!enabled) {
            viewPager.setVisibility(View.GONE);
            adapter.submit(java.util.Collections.emptyList());
            MovieWorker.cancelAll(activity);
            return;
        }

        handler.post(delayedInitRunnable);
        MovieWorker.schedule(activity);
        MovieWorker.refreshSoon(activity);
    }

    private void loadCachedMovies() {
        executor.execute(() -> {
            try {
                List<MovieItem> movies = repository.loadStartupMovies();
                activity.runOnUiThread(() -> {
                    if (!started || !enabled || activity.isFinishing()) {
                        return;
                    }
                    if (movies == null || movies.isEmpty()) {
                        viewPager.setVisibility(View.GONE);
                        return;
                    }
                    adapter.submit(movies);
                    viewPager.setCurrentItem(0, false);
                    viewPager.setVisibility(View.VISIBLE);
                    scheduleNextSlide();
                });
            } catch (Throwable throwable) {
                Tuils.toFile(throwable);
                activity.runOnUiThread(() -> viewPager.setVisibility(View.GONE));
            }
        });
    }

    private void scheduleNextSlide() {
        handler.removeCallbacks(slideRunnable);
        if (enabled && started && adapter.size() > 1) {
            handler.postDelayed(slideRunnable, SLIDE_WAIT_MS);
        }
    }
}
