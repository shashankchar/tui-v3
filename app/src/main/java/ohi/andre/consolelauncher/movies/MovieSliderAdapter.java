package ohi.andre.consolelauncher.movies;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import ohi.andre.consolelauncher.R;

public class MovieSliderAdapter extends RecyclerView.Adapter<MovieSliderAdapter.MovieViewHolder> {

    private final LayoutInflater inflater;
    private final MoviePosterLoader posterLoader;
    private final List<MovieItem> movies = new ArrayList<>();

    public MovieSliderAdapter(LayoutInflater inflater, MoviePosterLoader posterLoader) {
        this.inflater = inflater;
        this.posterLoader = posterLoader;
    }

    public void submit(List<MovieItem> items) {
        movies.clear();
        movies.addAll(items);
        notifyDataSetChanged();
    }

    public int size() {
        return movies.size();
    }

    @NonNull
    @Override
    public MovieViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = inflater.inflate(R.layout.item_movie_card, parent, false);
        return new MovieViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull MovieViewHolder holder, int position) {
        MovieItem movie = movies.get(position);
        holder.titleView.setText(movie.title);
        holder.ratingView.setText(String.format(Locale.US, "%.1f  •  %d", movie.rating, movie.year));
        posterLoader.load(holder.posterView, movie.posterPath);
    }

    @Override
    public int getItemCount() {
        return movies.size();
    }

    static class MovieViewHolder extends RecyclerView.ViewHolder {

        private final ImageView posterView;
        private final TextView titleView;
        private final TextView ratingView;

        MovieViewHolder(@NonNull View itemView) {
            super(itemView);
            posterView = itemView.findViewById(R.id.movie_poster);
            titleView = itemView.findViewById(R.id.movie_title);
            ratingView = itemView.findViewById(R.id.movie_rating);
        }
    }
}
