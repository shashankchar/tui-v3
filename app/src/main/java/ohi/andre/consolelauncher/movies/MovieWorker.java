package ohi.andre.consolelauncher.movies;

import android.content.Context;
import android.content.Intent;

import androidx.annotation.NonNull;
import androidx.localbroadcastmanager.content.LocalBroadcastManager;
import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import java.util.List;
import java.util.concurrent.TimeUnit;

public class MovieWorker extends Worker {

    public static final String UNIQUE_PERIODIC_WORK = "movie_slider_periodic_refresh";
    public static final String UNIQUE_IMMEDIATE_WORK = "movie_slider_immediate_refresh";

    public MovieWorker(@NonNull Context context, @NonNull WorkerParameters workerParams) {
        super(context, workerParams);
    }

    @NonNull
    @Override
    public Result doWork() {
        try {
            List<MovieItem> movies = new MovieRepository(getApplicationContext()).refreshMovies();
            if (movies == null || movies.isEmpty()) {
                return Result.success();
            }
            LocalBroadcastManager.getInstance(getApplicationContext())
                    .sendBroadcast(new Intent(MovieController.ACTION_MOVIES_UPDATED));
            return Result.success();
        } catch (Throwable throwable) {
            return Result.success();
        }
    }

    public static void schedule(Context context) {
        WorkManager workManager = WorkManager.getInstance(context.getApplicationContext());
        Constraints constraints = new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build();

        PeriodicWorkRequest periodicWorkRequest =
                new PeriodicWorkRequest.Builder(MovieWorker.class, 1, TimeUnit.HOURS)
                        .setConstraints(constraints)
                        .build();

        workManager.enqueueUniquePeriodicWork(
                UNIQUE_PERIODIC_WORK,
                ExistingPeriodicWorkPolicy.UPDATE,
                periodicWorkRequest
        );
    }

    public static void refreshSoon(Context context) {
        Constraints constraints = new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build();

        OneTimeWorkRequest oneTimeWorkRequest =
                new OneTimeWorkRequest.Builder(MovieWorker.class)
                        .setConstraints(constraints)
                        .build();

        WorkManager.getInstance(context.getApplicationContext()).enqueueUniqueWork(
                UNIQUE_IMMEDIATE_WORK,
                ExistingWorkPolicy.REPLACE,
                oneTimeWorkRequest
        );
    }

    public static void cancelAll(Context context) {
        WorkManager workManager = WorkManager.getInstance(context.getApplicationContext());
        workManager.cancelUniqueWork(UNIQUE_IMMEDIATE_WORK);
        workManager.cancelUniqueWork(UNIQUE_PERIODIC_WORK);
    }
}
