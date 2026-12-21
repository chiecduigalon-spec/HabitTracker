package vn.edu.hau.habit;

import android.app.Activity;
import android.content.Intent;
import android.view.View;

public class NavHelper {
    public static void bind(Activity from, int buttonId, Class<?> to, boolean finishCurrent) {
        View btn = from.findViewById(buttonId);
        if (btn != null) {
            btn.setOnClickListener(v -> {
                from.startActivity(new Intent(from, to));
                if (finishCurrent) {
                    from.finish();
                }
            });
        }
    }
}