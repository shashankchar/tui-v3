package ohi.andre.consolelauncher.movies;

public class MovieItem {

    public final int id;
    public final String title;
    public final String posterPath;
    public final double rating;
    public final int year;

    public MovieItem(int id, String title, String posterPath, double rating, int year) {
        this.id = id;
        this.title = title;
        this.posterPath = posterPath;
        this.rating = rating;
        this.year = year;
    }
}
