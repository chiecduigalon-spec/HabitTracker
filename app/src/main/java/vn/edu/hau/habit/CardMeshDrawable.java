package vn.edu.hau.habit;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewOutlineProvider;

import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

public class CardMeshDrawable extends Drawable {

    private final int baseColor;
    private final int topLeftColor;
    private final int topRightColor;
    private final int bottomLeftColor;
    private final int bottomRightColor;
    private final float cornerRadiusPx;
    private final float radiusFactor;

    private final Paint basePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint blobTopLeft = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint blobTopRight = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint blobBottomLeft = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint blobBottomRight = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Path clipPath = new Path();
    private final RectF rectF = new RectF();
    private int currentAlpha = 255;

    public CardMeshDrawable(
            @ColorInt int baseColor,
            @ColorInt int topLeftColor,
            @ColorInt int topRightColor,
            @ColorInt int bottomLeftColor,
            @ColorInt int bottomRightColor,
            float cornerRadiusPx
    ) {
        this(
                baseColor,
                topLeftColor,
                topRightColor,
                bottomLeftColor,
                bottomRightColor,
                cornerRadiusPx,
                0.92f
        );
    }

    public CardMeshDrawable(
            @ColorInt int baseColor,
            @ColorInt int topLeftColor,
            @ColorInt int topRightColor,
            @ColorInt int bottomLeftColor,
            @ColorInt int bottomRightColor,
            float cornerRadiusPx,
            float radiusFactor
    ) {
        this.baseColor = baseColor;
        this.topLeftColor = topLeftColor;
        this.topRightColor = topRightColor;
        this.bottomLeftColor = bottomLeftColor;
        this.bottomRightColor = bottomRightColor;
        this.cornerRadiusPx = Math.max(0f, cornerRadiusPx);
        this.radiusFactor = Math.max(0.2f, radiusFactor);

        basePaint.setColor(baseColor);
        basePaint.setStyle(Paint.Style.FILL);

        PorterDuffXfermode blendMode = new PorterDuffXfermode(PorterDuff.Mode.SRC_OVER);
        Paint[] blobs = {blobTopLeft, blobTopRight, blobBottomLeft, blobBottomRight};
        for (Paint blob : blobs) {
            blob.setStyle(Paint.Style.FILL);
            blob.setXfermode(blendMode);
        }
    }

    public static CardMeshDrawable forWater(float cornerRadiusPx) {
        return new CardMeshDrawable(
                Color.parseColor("#E6F0E4"),
                Color.parseColor("#D7EAD8"),
                Color.parseColor("#F0F6EC"),
                Color.parseColor("#C6DFD7"),
                Color.parseColor("#DCEBD3"),
                cornerRadiusPx
        );
    }

    public static CardMeshDrawable forReading(float cornerRadiusPx) {
        return new CardMeshDrawable(
                Color.parseColor("#ECEED2"),
                Color.parseColor("#F6F7E2"),
                Color.parseColor("#E1E8C2"),
                Color.parseColor("#E6E7BE"),
                Color.parseColor("#D3DFB8"),
                cornerRadiusPx
        );
    }

    public static CardMeshDrawable forWalking(float cornerRadiusPx) {
        return new CardMeshDrawable(
                Color.parseColor("#EFE8CD"),
                Color.parseColor("#F8F3E0"),
                Color.parseColor("#E6E4C5"),
                Color.parseColor("#E9D7B7"),
                Color.parseColor("#D7E3C3"),
                cornerRadiusPx
        );
    }

    public static CardMeshDrawable forSleep(float cornerRadiusPx) {
        return new CardMeshDrawable(
                Color.parseColor("#DCE7DE"),
                Color.parseColor("#EBF2EA"),
                Color.parseColor("#D5E4D9"),
                Color.parseColor("#C8DDD4"),
                Color.parseColor("#C2D5CC"),
                cornerRadiusPx
        );
    }

    public static void applyOutline(@NonNull View target, float cornerRadiusPx) {
        target.setClipToOutline(true);
        target.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), cornerRadiusPx);
            }
        });
        target.invalidateOutline();
    }

    @Override
    protected void onBoundsChange(@NonNull Rect bounds) {
        super.onBoundsChange(bounds);
        float w = bounds.width();
        float h = bounds.height();
        if (w <= 0f || h <= 0f) {
            return;
        }

        rectF.set(bounds);
        clipPath.reset();
        clipPath.addRoundRect(rectF, cornerRadiusPx, cornerRadiusPx, Path.Direction.CW);

        float baseRadius = Math.max(w, h) * radiusFactor;

        blobTopLeft.setShader(createRadial(w * 0.10f, h * 0.10f, baseRadius, topLeftColor));
        blobTopRight.setShader(createRadial(w * 0.90f, h * 0.15f, baseRadius * 0.95f, topRightColor));
        blobBottomLeft.setShader(createRadial(w * 0.15f, h * 0.90f, baseRadius, bottomLeftColor));
        blobBottomRight.setShader(createRadial(w * 0.90f, h * 0.90f, baseRadius * 0.95f, bottomRightColor));
    }

    private RadialGradient createRadial(float cx, float cy, float radius, @ColorInt int color) {
        int transparent = Color.argb(0, Color.red(color), Color.green(color), Color.blue(color));
        return new RadialGradient(
                cx,
                cy,
                Math.max(1f, radius),
                new int[]{color, transparent},
                new float[]{0f, 1f},
                Shader.TileMode.CLAMP
        );
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        if (rectF.isEmpty()) {
            return;
        }

        int saveClip = canvas.save();
        canvas.clipPath(clipPath);

        int saveLayer = canvas.saveLayer(rectF, null);
        canvas.drawRect(rectF, basePaint);
        canvas.drawRect(rectF, blobTopLeft);
        canvas.drawRect(rectF, blobTopRight);
        canvas.drawRect(rectF, blobBottomLeft);
        canvas.drawRect(rectF, blobBottomRight);
        canvas.restoreToCount(saveLayer);

        canvas.restoreToCount(saveClip);
    }

    @Override
    public void setAlpha(int alpha) {
        currentAlpha = Math.max(0, Math.min(255, alpha));
        basePaint.setAlpha(currentAlpha);
        blobTopLeft.setAlpha(currentAlpha);
        blobTopRight.setAlpha(currentAlpha);
        blobBottomLeft.setAlpha(currentAlpha);
        blobBottomRight.setAlpha(currentAlpha);
        invalidateSelf();
    }

    @Override
    public int getAlpha() {
        return currentAlpha;
    }

    @Override
    public void setColorFilter(@Nullable ColorFilter colorFilter) {
        basePaint.setColorFilter(colorFilter);
        blobTopLeft.setColorFilter(colorFilter);
        blobTopRight.setColorFilter(colorFilter);
        blobBottomLeft.setColorFilter(colorFilter);
        blobBottomRight.setColorFilter(colorFilter);
        invalidateSelf();
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}