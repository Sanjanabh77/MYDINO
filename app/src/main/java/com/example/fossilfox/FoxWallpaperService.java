package com.example.fossilfox;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.service.wallpaper.WallpaperService;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import java.util.Random;

public class FoxWallpaperService extends WallpaperService {
    /** true = the fox jumps by itself; false = tap to jump. */
    static final boolean AUTO_PLAY = false;

    static final int WHITE = 0xFFFFFFFF, GREY = 0xFF777777, BLACK = 0xFF000000;

    static final String[] FOX = {
        "..............#..#",
        "..............####",
        ".............##.##",
        ".##..........#####",
        "####.........###..",
        "#####..########...",
        ".############.....",
        "...##########.....",
        "...#########......"};
    static final String[] RUN_A = {"..##.....##", "..#.......#", ".##.......##"};
    static final String[] RUN_B = {"....##.##", "....#...#", "....##..##"};
    static final String[] JUMP = {"..##.....##", ".##.......##"};

    // Obstacles: boulders and crystals of different heights
    static final String[][] ROCKS = {
        {"...###....", "..#####.#.", ".###.####.", "#####.####", "##########"},
        {"...#...", "..###..", "..###.#", "#.##..#", "###.###", "###.###",
         "###.##.", "##.###.", "#######"},
        {"....#....", "...###...", "...##.#..", "..###.##.", "..###.##.", "#.##..##.",
         "####.###.", "###..###.", "###.####.", "###.###.#", "##.######", "#########"}};

    static final String[] CLOUD = {
        "........####........",
        ".....##########.....",
        "..################..",
        "####################"};
    static final String[] MOON = {"..####", ".###..", "###...", "###...", "###...", ".###..", "..####"};

    static final String[] FOSSIL = {
        "..###...................................",
        ".##.##..................................",
        ".######.................................",
        "..#.###.................................",
        ".....##.................................",
        "......##.......######...................",
        ".......##....##########.................",
        "........######.#.#.#.#####..............",
        "..........#.#.#.#.#.#.#..###............",
        "..........#.#.#.#.#.#.#....####.........",
        "..........##..#...#.##........#####.....",
        "..........#....#..#..#.............####.",
        ".........##...##.##..##................."};

    // 3x5 font, only the letters needed
    static final String LETTERS = "GAMEOVRTPS";
    static final String[] GLYPHS = {
        "####..#.##.####", "####.#####.##.#", "#.#####.##.##.#", "####..##.#..###",
        "####.##.##.####", "#.##.##.##.#.#.", "##.#.###.#.##.#", "###.#..#..#..#.",
        "####.#####..#..", "####..###..####"};

    @Override
    public Engine onCreateEngine() { return new FoxEngine(); }

    class FoxEngine extends Engine {
        private final Handler handler = new Handler(Looper.getMainLooper());
        private final Paint paint = new Paint();
        private final Random random = new Random();
        private final int W = 120;                 // virtual width in pixels
        private int H = 260, groundY = 130, cell = 9, offsetX;
        private boolean visible, ready, over;
        private long last, overAt;
        private float time, scroll, speed, jumpY, velocity, rockX;
        private int rock;
        private final float[][] stars = new float[30][3];
        private final float[][] dirt = new float[220][3];
        private final float[][] clouds = {{10, 0.15f}, {75, 0.32f}, {45, 0.6f}};

        private final Runnable loop = new Runnable() {
            @Override public void run() {
                if (!visible || !ready) return;
                long start = SystemClock.uptimeMillis();
                float dt = Math.min((start - last) / 16.667f, 3f);
                last = start;
                update(dt);
                draw();
                long spent = SystemClock.uptimeMillis() - start;
                handler.postDelayed(this, Math.max(1, 16 - spent));
            }
        };

        @Override
        public void onCreate(SurfaceHolder holder) {
            super.onCreate(holder);
            setTouchEventsEnabled(true);
            paint.setAntiAlias(false);
            for (float[][] set : new float[][][] {stars, dirt})
                for (float[] p : set)
                    for (int i = 0; i < 3; i++) p[i] = random.nextFloat();
            reset();
        }

        private void reset() {
            over = false;
            jumpY = velocity = 0;
            speed = 1.1f;
            rockX = W + 20;
            rock = random.nextInt(ROCKS.length);
        }

        private void jump() {
            if (jumpY == 0) velocity = 3f;
        }

        private void update(float dt) {
            time += dt;
            for (float[] c : clouds) {
                c[0] -= 0.08f * dt;
                if (c[0] < -22) c[0] = W + random.nextInt(30);
            }
            if (over) {
                if (AUTO_PLAY && SystemClock.uptimeMillis() - overAt > 1500) reset();
                return;
            }
            speed = Math.min(2f, speed + 0.0002f * dt);
            scroll += speed * dt;
            rockX -= speed * dt;

            float gap = rockX - 30;               // fox spans x = 12..30
            if (AUTO_PLAY && gap > 0 && gap < speed * 12) jump();

            if (jumpY > 0 || velocity > 0) {
                velocity -= 0.15f * dt;
                jumpY = Math.max(0, jumpY + velocity * dt);
                if (jumpY == 0) velocity = 0;
            }

            String[] r = ROCKS[rock];
            if (rockX + r[0].length() - 2 > 15 && rockX + 2 < 27 && jumpY < r.length - 2) {
                over = true;
                overAt = SystemClock.uptimeMillis();
            }
            if (rockX < -12) {
                rockX = W + random.nextInt(60);
                rock = random.nextInt(ROCKS.length);
            }
        }

        private void px(Canvas c, int x, int y, int w, int h, int color) {
            paint.setColor(color);
            int left = offsetX + x * cell, top = y * cell;
            c.drawRect(left, top, left + w * cell, top + h * cell, paint);
        }

        /** Draws a pixel matrix: every '#' is one square block. */
        private void sprite(Canvas c, String[] rows, int x, int y, int scale, int color) {
            for (int j = 0; j < rows.length; j++)
                for (int i = 0; i < rows[j].length(); i++)
                    if (rows[j].charAt(i) == '#')
                        px(c, x + i * scale, y + j * scale, scale, scale, color);
        }

        private void text(Canvas c, String s, int y, int scale) {
            int x = (W - (s.length() * 4 - 1) * scale) / 2;
            for (char ch : s.toCharArray()) {
                int g = LETTERS.indexOf(ch);
                if (g >= 0)
                    for (int i = 0; i < 15; i++)
                        if (GLYPHS[g].charAt(i) == '#')
                            px(c, x + i % 3 * scale, y + i / 3 * scale, scale, scale, WHITE);
                x += 4 * scale;
            }
        }

        private void scene(Canvas c) {
            c.drawColor(BLACK);
            for (float[] s : stars) {
                if (Math.sin(time * 0.03 + s[2] * 20) > -0.7)
                    px(c, (int) (s[0] * W), (int) (s[1] * (groundY - 25)), 1, 1, WHITE);
            }
            sprite(c, MOON, 96, H / 12, 1, WHITE);
            for (float[] cl : clouds)
                sprite(c, CLOUD, (int) cl[0], (int) (cl[1] * groundY), 1, WHITE);

            px(c, 0, groundY, W, 1, WHITE);
            for (float[] d : dirt) {
                int x = Math.floorMod((int) (d[0] * W - scroll), W);
                int y = groundY + 3 + (int) (d[1] * (H - groundY - 3));
                px(c, x, y, d[2] > 0.85f ? 2 : 1, 1, WHITE);
            }

            int fy = H - 48;                       // clear of the navigation bar
            px(c, 18, fy - 3, 84, 32, BLACK);      // keep dirt off the fossil
            sprite(c, FOSSIL, 20, fy, 2, GREY);

            String[] r = ROCKS[rock];
            sprite(c, r, Math.round(rockX), groundY - r.length, 1, WHITE);

            String[] legs = jumpY > 0 ? JUMP : ((int) (time / 6) % 2 == 0 ? RUN_A : RUN_B);
            int top = groundY - FOX.length - 3 - Math.round(jumpY);
            sprite(c, FOX, 12, top, 1, WHITE);
            sprite(c, legs, 13, top + FOX.length, 1, WHITE);

            if (over) {
                text(c, "GAME OVER", groundY - 60, 2);
                if (!AUTO_PLAY) text(c, "TAP TO RESTART", groundY - 44, 1);
            }
        }

        private void draw() {
            SurfaceHolder holder = getSurfaceHolder();
            Canvas c = null;
            try {
                c = Build.VERSION.SDK_INT >= 26 ? holder.lockHardwareCanvas() : holder.lockCanvas();
                if (c != null) scene(c);
            } finally {
                if (c != null) holder.unlockCanvasAndPost(c);
            }
        }

        private void start() {
            handler.removeCallbacks(loop);
            last = SystemClock.uptimeMillis();
            if (visible && ready) handler.post(loop);
        }

        @Override
        public void onVisibilityChanged(boolean isVisible) {
            visible = isVisible;
            start();
        }

        @Override
        public void onSurfaceChanged(SurfaceHolder holder, int format, int width, int height) {
            super.onSurfaceChanged(holder, format, width, height);
            cell = Math.max(1, width / W);
            offsetX = (width - W * cell) / 2;
            H = height / cell;
            groundY = H / 2;
            ready = true;
            start();
        }

        @Override
        public void onSurfaceDestroyed(SurfaceHolder holder) {
            ready = false;
            handler.removeCallbacks(loop);
            super.onSurfaceDestroyed(holder);
        }

        @Override
        public void onDestroy() {
            handler.removeCallbacks(loop);
            super.onDestroy();
        }

        @Override
        public void onTouchEvent(MotionEvent event) {
            if (AUTO_PLAY || event.getActionMasked() != MotionEvent.ACTION_DOWN) return;
            if (over) reset(); else jump();
        }
    }
}
