package vn.edu.hau.habit;

import android.app.Activity;
import android.content.Intent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;

public final class NavHelper {
    private NavHelper() {}

    public static void bind(Activity from, int buttonId, Class<?> destination, boolean finishCurrent) {
        View item = from.findViewById(buttonId);
        if (item == null) return;

        boolean selected = destination.isInstance(from) && destination != MainActivity.class;
        applySelection(from, item, selected);
        item.setOnClickListener(v -> {
            if (destination.isInstance(from)) return;
            from.startActivity(new Intent(from, destination));
            if (finishCurrent) from.finish();
        });
    }

    private static void applySelection(Activity activity, View item, boolean selected) {
        // MainActivity dùng FrameLayout này làm vòng Streak có thể bấm được,
        // không phải một mục của thanh điều hướng cần highlight.
        if (item.getId() == R.id.btnCenterCapy || item.getId() == R.id.layoutProgress) return;
        int padding = Math.round(8 * activity.getResources().getDisplayMetrics().density);

        if (item instanceof FrameLayout) {
            FrameLayout frame = (FrameLayout) item;
            if (frame.getChildCount() > 0 && !(frame.getChildAt(0) instanceof ImageView)) {
                View highlight = frame.getChildAt(0);
                highlight.setVisibility(selected ? View.VISIBLE : View.GONE);
                highlight.setBackgroundResource(R.drawable.bg_circle_nav);
            } else {
                frame.setBackground(selected ? activity.getDrawable(R.drawable.bg_circle_nav) : null);
            }
        } else if (item instanceof ImageView) {
            item.setBackground(selected ? activity.getDrawable(R.drawable.bg_circle_nav) : null);
            item.setPadding(selected ? padding : 0, selected ? padding : 0,
                    selected ? padding : 0, selected ? padding : 0);
        }
    }
}
