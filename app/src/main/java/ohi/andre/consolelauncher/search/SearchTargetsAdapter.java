package ohi.andre.consolelauncher.search;

import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

import ohi.andre.consolelauncher.R;

public class SearchTargetsAdapter extends RecyclerView.Adapter<SearchTargetsAdapter.TargetViewHolder> {

    public interface Listener {
        void onTargetClicked(SearchTarget target);
        void onAddClicked();
        void onTargetLongPressed(View anchor, SearchTarget target, int position);
    }

    private static final int TYPE_TARGET = 1;
    private static final int TYPE_ADD = 2;

    private final LayoutInflater inflater;
    private final PackageManager packageManager;
    private final Listener listener;
    private final List<SearchTarget> targets;
    private String selectedPackage;

    public SearchTargetsAdapter(Context context, List<SearchTarget> targets, Listener listener) {
        this.inflater = LayoutInflater.from(context);
        this.packageManager = context.getPackageManager();
        this.targets = targets;
        this.listener = listener;
    }

    public void setSelectedPackage(String selectedPackage) {
        this.selectedPackage = selectedPackage;
        notifyDataSetChanged();
    }

    @Override
    public int getItemViewType(int position) {
        return position == targets.size() ? TYPE_ADD : TYPE_TARGET;
    }

    @NonNull
    @Override
    public TargetViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = inflater.inflate(R.layout.item_search_target, parent, false);
        return new TargetViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull TargetViewHolder holder, int position) {
        if (getItemViewType(position) == TYPE_ADD) {
            holder.bindAdd(listener);
            return;
        }

        SearchTarget target = targets.get(position);
        boolean selected = target.packageName.equals(selectedPackage);
        holder.bindTarget(target, selected, packageManager, listener, position);
    }

    @Override
    public int getItemCount() {
        return targets.size() + 1;
    }

    static class TargetViewHolder extends RecyclerView.ViewHolder {

        private final ImageView iconView;

        TargetViewHolder(@NonNull View itemView) {
            super(itemView);
            iconView = itemView.findViewById(R.id.search_target_icon);
            iconView.setClipToOutline(true);
        }

        void bindTarget(SearchTarget target, boolean selected, PackageManager packageManager, Listener listener, int position) {
            try {
                Drawable icon = packageManager.getApplicationIcon(target.packageName);
                iconView.setImageDrawable(icon);
            } catch (Exception e) {
                iconView.setImageResource(android.R.drawable.sym_def_app_icon);
            }

            iconView.setBackgroundResource(selected ? R.drawable.search_target_selected_background : R.drawable.search_target_background);
            itemView.setScaleX(selected ? 1.12f : 1f);
            itemView.setScaleY(selected ? 1.12f : 1f);
            itemView.setOnClickListener(v -> listener.onTargetClicked(target));
            itemView.setOnLongClickListener(v -> {
                listener.onTargetLongPressed(v, target, position);
                return true;
            });
        }

        void bindAdd(Listener listener) {
            iconView.setImageResource(R.drawable.ic_add_target);
            iconView.setBackgroundResource(R.drawable.search_target_background);
            itemView.setScaleX(1f);
            itemView.setScaleY(1f);
            itemView.setOnClickListener(v -> listener.onAddClicked());
            itemView.setOnLongClickListener(null);
        }
    }
}
