package vn.edu.hau.habit;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.View;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;


public class ConfettiView extends View {

    private static final int[] COLORS = {
            0xFFF48D5B, // cam
            0xFFFFD54F, // vàng
            0xFF8BB954, // xanh lá
            0xFFFF8FAB, // hồng
            0xFFFFFFFF  // trắng
    };
    private static final int SHAPE_STAR = 0;
    private static final int SHAPE_DOT = 1;
    private static final int SHAPE_BAR = 2;

    private static final float RAIN_SECONDS = 3.5f;

    private static final class Piece {
        float x, y, vx, vy, rot, spin, size, age, life, sway, swayPhase;
        int color, shape;
        boolean rain;
    }

    private final List<Piece> pieces = new ArrayList<>();
    private final Random rnd = new Random();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path star = new Path();
    private final RectF rect = new RectF();
    private final float density;

    private boolean started;
    private long lastTime;
    private float elapsed;
    private float rainCarry;

    public ConfettiView(Context context) {
        super(context);
        density = context.getResources().getDisplayMetrics().density;
        setClickable(false);
        setFocusable(false);
        // Ngôi sao 5 cánh, bán kính ngoài = 1, bán kính trong = 0,45
        for (int i = 0; i < 10; i++) {
            double ang = -Math.PI / 2 + i * Math.PI / 5;
            float r = (i % 2 == 0) ? 1f : 0.45f;
            float px = (float) (Math.cos(ang) * r);
            float py = (float) (Math.sin(ang) * r);
            if (i == 0) {
                star.moveTo(px, py);
            } else {
                star.lineTo(px, py);
            }
        }
        star.close();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (!started && w > 0 && h > 0) {
            started = true;
            burst(w * 0.08f, h, 1f);   // góc dưới trái bắn chéo sang phải
            burst(w * 0.92f, h, -1f);  // góc dưới phải bắn chéo sang trái
            lastTime = SystemClock.uptimeMillis();
            postInvalidateOnAnimation();
        }
    }

    /** Bắn một loạt hạt từ (x, y); dir = 1 bắn sang phải, -1 bắn sang trái. */
    private void burst(float x, float y, float dir) {
        for (int i = 0; i < 42; i++) {
            Piece p = newPiece();
            p.x = x;
            p.y = y;
            float speed = (520 + rnd.nextFloat() * 620) * density;
            double ang = Math.toRadians(55 + rnd.nextFloat() * 35); // 55..90 độ so với mặt đất
            p.vx = (float) (Math.cos(ang) * speed) * dir;
            p.vy = (float) (-Math.sin(ang) * speed);
            p.life = 3.2f + rnd.nextFloat() * 1.6f;
            pieces.add(p);
        }
    }

    private void spawnRain(int width) {
        Piece p = newPiece();
        p.rain = true;
        p.x = rnd.nextFloat() * width;
        p.y = -20 * density;
        p.vx = 0;
        p.vy = (70 + rnd.nextFloat() * 120) * density;
        p.sway = (14 + rnd.nextFloat() * 26) * density;
        p.swayPhase = rnd.nextFloat() * 6.28f;
        p.life = 6f;
        pieces.add(p);
    }

    private Piece newPiece() {
        Piece p = new Piece();
        float roll = rnd.nextFloat();
        p.shape = roll < 0.6f ? SHAPE_STAR : (roll < 0.8f ? SHAPE_DOT : SHAPE_BAR);
        p.color = COLORS[rnd.nextInt(COLORS.length)];
        p.size = (p.shape == SHAPE_STAR ? 7 + rnd.nextFloat() * 9 : 3 + rnd.nextFloat() * 4) * density;
        p.rot = rnd.nextFloat() * 360f;
        p.spin = (rnd.nextFloat() - 0.5f) * 540f;
        return p;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (!started) {
            return;
        }
        long now = SystemClock.uptimeMillis();
        float dt = Math.min(0.05f, (now - lastTime) / 1000f);
        lastTime = now;
        elapsed += dt;

        // Đợt sao rơi nhẹ từ trên xuống trong vài giây đầu
        if (elapsed < RAIN_SECONDS) {
            rainCarry += dt * 22f; // ~22 hạt mỗi giây
            while (rainCarry >= 1f) {
                rainCarry -= 1f;
                spawnRain(getWidth());
            }
        }

        float gravity = 1100f * density;
        for (int i = pieces.size() - 1; i >= 0; i--) {
            Piece p = pieces.get(i);
            p.age += dt;
            if (p.rain) {
                p.y += p.vy * dt;
                p.x += (float) Math.cos(p.age * 2.2f + p.swayPhase) * p.sway * dt;
            } else {
                p.vy += gravity * dt;
                p.vx *= (1f - 0.7f * dt); // lực cản không khí
                p.x += p.vx * dt;
                p.y += p.vy * dt;
            }
            p.rot += p.spin * dt;
            if (p.age > p.life || p.y > getHeight() + 40 * density) {
                pieces.remove(i);
                continue;
            }
            float fade = Math.min(1f, (p.life - p.age) / 0.6f); // mờ dần ở 0,6 giây cuối
            paint.setColor(p.color);
            paint.setAlpha((int) (255 * Math.max(0f, fade)));
            canvas.save();
            canvas.translate(p.x, p.y);
            canvas.rotate(p.rot);
            switch (p.shape) {
                case SHAPE_STAR:
                    canvas.scale(p.size, p.size);
                    canvas.drawPath(star, paint);
                    break;
                case SHAPE_DOT:
                    canvas.drawCircle(0, 0, p.size * 0.6f, paint);
                    break;
                default:
                    rect.set(-p.size, -p.size * 0.35f, p.size, p.size * 0.35f);
                    canvas.drawRoundRect(rect, p.size * 0.2f, p.size * 0.2f, paint);
                    break;
            }
            canvas.restore();
        }

        if (!pieces.isEmpty() || elapsed < RAIN_SECONDS) {
            postInvalidateOnAnimation();
        }
    }
}