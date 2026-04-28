package ohi.andre.consolelauncher.movies;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.InputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public class MoviePosterLoader {

    private static final String BASE_URL = "https://image.tmdb.org/t/p/w500";
    private static final LruCache<String, Bitmap> CACHE = new LruCache<>((int) (Runtime.getRuntime().maxMemory() / 16));

    private final OkHttpClient client = new OkHttpClient();
    private final ExecutorService executor = Executors.newFixedThreadPool(2);

    public void load(ImageView imageView, String posterPath) {
        if (posterPath == null || posterPath.length() == 0) {
            imageView.setImageDrawable(null);
            return;
        }

        Bitmap cached = CACHE.get(posterPath);
        if (cached != null) {
            imageView.setImageBitmap(cached);
            return;
        }

        imageView.setImageDrawable(null);
        executor.execute(() -> {
            Request request = new Request.Builder().url(BASE_URL + posterPath).get().build();
            try (Response response = client.newCall(request).execute()) {
                if (!response.isSuccessful() || response.body() == null) {
                    return;
                }
                InputStream stream = response.body().byteStream();
                Bitmap bitmap = BitmapFactory.decodeStream(stream);
                if (bitmap == null) {
                    return;
                }
                CACHE.put(posterPath, bitmap);
                imageView.post(() -> imageView.setImageBitmap(bitmap));
            } catch (Exception ignored) {
            }
        });
    }
}
