package com.premium.serpentia;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Build;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.DisplayCutout;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;

import java.util.HashMap;
import java.util.Locale;
import java.util.Random;

public class GameView extends View {

    // ------------------------------------------------------------------ constants
    static final int MENU = 0, COUNTDOWN = 1, PLAYING = 2, PAUSED = 3, OVER = 4;
    static final int[] DX = {0, 1, 0, -1}, DY = {-1, 0, 1, 0};

    static final String[] SKIN_NAME = {"AURORA", "MAGMA", "ESMERALDA", "ORO REAL", "NEBULOSA", "FANTASMA"};
    static final int[] SKIN_HEAD = {0xFF00F0FF, 0xFFFFB238, 0xFF63FFA0, 0xFFFFE58A, 0xFFFF6AE6, 0xFFF2F6FF};
    static final int[] SKIN_TAIL = {0xFF7A3DFF, 0xFFFF2D55, 0xFF0096A8, 0xFFB86E00, 0xFF3F5BFF, 0xFF4A5577};
    static final int[] SKIN_FOOD = {0xFFFF3D81, 0xFF38D9FF, 0xFFFF5E8A, 0xFF9A6BFF, 0xFF4DFFD2, 0xFFFF4D6D};
    static final int[] SKIN_UNLOCK = {0, 60, 150, 250, 400, 600};
    static final int GOLD = 0xFFFFD34D;
    static final int DEAD = 0xFF2A2F45;
    static final int WHITE = 0xFFFFFFFF;
    static final long COMBO_WINDOW = 3200;
    static final String TITLE = "SERPENTIA";

    static final int B_NONE = 0, B_PLAY = 1, B_SKIN_L = 2, B_SKIN_R = 3, B_MODE_C = 4, B_MODE_I = 5,
            B_SOUND = 6, B_PAUSE = 7, B_RESUME = 8, B_PMENU = 9, B_RETRY = 10, B_OMENU = 11;

    // ------------------------------------------------------------------ systems
    final float dp;
    final SharedPreferences prefs;
    final Sfx sfx;
    final Vibrator vib;
    final Random rnd = new Random();

    int W, H, safeTop, safeBottom, cutTop, cutBottom;
    int state = MENU;
    long stateTime, lastFrame;
    boolean running = true;

    // ------------------------------------------------------------------ board / snake
    int cols = 16, rows = 28, cap;
    float cell, bx, by, bw, bh;
    int[] sx, sy, px, py;
    float[] ptX, ptY, gridPts;
    int len, prevLen, dir = 1, moveDir = 1, pendingGrow;
    final int[] q = new int[3];
    int qn;
    int foodX, foodY;
    long foodSpawn;
    boolean goldOn;
    int goldX, goldY;
    long goldStart, goldEnd;
    float stepMs = 150;
    double lastStep;
    boolean started;
    long frozenAt, goTime, deathTime;
    int score, combo = 1, maxCombo = 1, eaten;
    long lastEat;
    float shownScore, playTimeMs;
    boolean newRecord, recordPlayed;
    String unlockMsg;
    float shake;
    int cdLast = -1;
    final int[] bulge = new int[12];
    int bulgeN;

    // ------------------------------------------------------------------ settings
    int skin;
    boolean wrap;
    final int[] best = new int[2];
    float modeAnim;

    // ------------------------------------------------------------------ fx
    static final int PM = 700;
    final float[] pX = new float[PM], pY = new float[PM], pVX = new float[PM], pVY = new float[PM],
            pL = new float[PM], pML = new float[PM], pS = new float[PM];
    final int[] pC = new int[PM];
    int pN;

    static final int RN = 14;
    final float[] rgX = new float[RN], rgY = new float[RN], rgR = new float[RN];
    final long[] rgT = new long[RN];
    final int[] rgC = new int[RN];
    int rgI;

    static final int PN = 12;
    final String[] popS = new String[PN];
    final float[] popX = new float[PN], popY = new float[PN];
    final long[] popT = new long[PN];
    final int[] popC = new int[PN];
    int popI;

    static final int NS = 80;
    final float[] stX = new float[NS], stY = new float[NS], stS = new float[NS], stP = new float[NS],
            stV = new float[NS], stF = new float[NS];

    final float[] demoX = new float[40], demoY = new float[40];

    // ------------------------------------------------------------------ paint
    final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint glowP = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    final Paint bgP = new Paint(), vigP = new Paint();
    final Paint dotP = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Path glowPath = new Path(), tmpPath = new Path();
    final Matrix shimmerM = new Matrix();
    final HashMap<Integer, Shader> glowCache = new HashMap<>(), sphereCache = new HashMap<>();
    Shader btnShader, titleShader, goldShader, shimmerShader;
    DashPathEffect dash;
    final Typeface tfBlack, tfBold, tfMed, tfLight;
    float titleSize;

    final RectF rPlay = new RectF(), rSkinL = new RectF(), rSkinR = new RectF(), rModeAll = new RectF(),
            rModeC = new RectF(), rModeI = new RectF(), rSound = new RectF(), rPause = new RectF(),
            rResume = new RectF(), rPMenu = new RectF(), rRetry = new RectF(), rOMenu = new RectF(),
            rCardOver = new RectF(), rCardPause = new RectF(), rBadge = new RectF(), rTmp = new RectF();

    // touch
    float swX, swY;
    int pressed = B_NONE;

    public GameView(Context ctx) {
        super(ctx);
        dp = getResources().getDisplayMetrics().density;
        prefs = ctx.getSharedPreferences("serpentia", Context.MODE_PRIVATE);
        best[0] = prefs.getInt("best0", 0);
        best[1] = prefs.getInt("best1", 0);
        skin = prefs.getInt("skin", 0);
        wrap = prefs.getBoolean("wrap", false);
        if (skin < 0 || skin >= SKIN_NAME.length || !unlocked(skin)) skin = 0;
        modeAnim = wrap ? 1 : 0;
        sfx = new Sfx(ctx);
        sfx.on = prefs.getBoolean("sound", true);
        vib = (Vibrator) ctx.getSystemService(Context.VIBRATOR_SERVICE);

        tfBlack = Typeface.create("sans-serif-black", Typeface.NORMAL);
        tfBold = Typeface.create("sans-serif", Typeface.BOLD);
        tfMed = Typeface.create("sans-serif-medium", Typeface.NORMAL);
        tfLight = Typeface.create("sans-serif-light", Typeface.NORMAL);

        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
        dotP.setStyle(Paint.Style.STROKE);
        dotP.setStrokeCap(Paint.Cap.ROUND);
        dash = new DashPathEffect(new float[]{10 * dp, 8 * dp}, 0);
        shimmerShader = new LinearGradient(0, 0, 90 * dp, 0,
                new int[]{0x00FFFFFF, 0x70FFFFFF, 0x00FFFFFF}, null, Shader.TileMode.CLAMP);

        for (int i = 0; i < NS; i++) {
            stX[i] = rnd.nextFloat();
            stY[i] = rnd.nextFloat();
            stS[i] = 0.5f + rnd.nextFloat() * 1.4f;
            stP[i] = rnd.nextFloat() * 6.28f;
            stV[i] = 0.004f + rnd.nextFloat() * 0.016f;
            stF[i] = 0.6f + rnd.nextFloat() * 2.2f;
        }
        setFocusable(true);
        setKeepScreenOn(true);
        stateTime = SystemClock.uptimeMillis();
    }

    // ================================================================== lifecycle
    void onHostPause() {
        if (state == PLAYING || state == COUNTDOWN) pauseGame(SystemClock.uptimeMillis());
        running = false;
        sfx.pool.autoPause();
    }

    void onHostResume() {
        running = true;
        lastFrame = 0;
        sfx.pool.autoResume();
        postInvalidateOnAnimation();
    }

    void release() { sfx.release(); }

    boolean onBack() {
        long now = SystemClock.uptimeMillis();
        switch (state) {
            case PLAYING:
            case COUNTDOWN:
                pauseGame(now);
                return true;
            case PAUSED:
                resumeGame(now);
                return true;
            case OVER:
                goMenu(now);
                return true;
            default:
                return false;
        }
    }

    @Override
    public WindowInsets onApplyWindowInsets(WindowInsets in) {
        if (Build.VERSION.SDK_INT >= 28) {
            DisplayCutout dc = in.getDisplayCutout();
            int t = dc != null ? dc.getSafeInsetTop() : 0, b = dc != null ? dc.getSafeInsetBottom() : 0;
            if (t != cutTop || b != cutBottom) {
                cutTop = t;
                cutBottom = b;
                layoutAll();
            }
        }
        return super.onApplyWindowInsets(in);
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        W = w;
        H = h;
        layoutAll();
    }

    void layoutAll() {
        if (W == 0 || H == 0) return;
        safeTop = cutTop + (int) (12 * dp);
        safeBottom = cutBottom + (int) (10 * dp);
        if (sx == null || state == MENU) {
            float m = 12 * dp;
            float top = safeTop + 94 * dp, bottom = H - safeBottom - 14 * dp;
            cols = (W / dp) > 600 ? 22 : 16;
            cell = (W - 2 * m) / cols;
            rows = Math.max(10, (int) ((bottom - top) / cell));
            bw = cols * cell;
            bh = rows * cell;
            bx = (W - bw) / 2f;
            by = Math.max(top, top + ((bottom - top) - bh) / 2f);
            cap = cols * rows;
            sx = new int[cap];
            sy = new int[cap];
            px = new int[cap];
            py = new int[cap];
            ptX = new float[cap];
            ptY = new float[cap];
            gridPts = new float[cap * 2];
            for (int y = 0, k = 0; y < rows; y++)
                for (int x = 0; x < cols; x++) {
                    gridPts[k++] = bx + (x + 0.5f) * cell;
                    gridPts[k++] = by + (y + 0.5f) * cell;
                }
        }
        float cx = W / 2f, pw = W * 0.64f;
        float playC = H - safeBottom - 100 * dp;
        rPlay.set(cx - pw / 2, playC - 31 * dp, cx + pw / 2, playC + 31 * dp);
        float modeC = playC - 98 * dp, mw = W * 0.68f;
        rModeAll.set(cx - mw / 2, modeC - 23 * dp, cx + mw / 2, modeC + 23 * dp);
        rModeC.set(rModeAll.left, rModeAll.top, cx, rModeAll.bottom);
        rModeI.set(cx, rModeAll.top, rModeAll.right, rModeAll.bottom);
        float skinC = modeC - 108 * dp, ar = 24 * dp, ax = W * 0.13f;
        rSkinL.set(ax - ar, skinC - ar, ax + ar, skinC + ar);
        rSkinR.set(W - ax - ar, skinC - ar, W - ax + ar, skinC + ar);
        rSound.set(W - 62 * dp, safeTop + 2 * dp, W - 14 * dp, safeTop + 50 * dp);
        rPause.set(W - bx - 46 * dp, safeTop + 20 * dp, W - bx + 2 * dp, safeTop + 68 * dp);

        float cw = W * 0.86f, T = H / 2f - 206 * dp;
        rCardOver.set(cx - cw / 2, T, cx + cw / 2, T + 412 * dp);
        rBadge.set(cx - 78 * dp, T + 146 * dp, cx + 78 * dp, T + 176 * dp);
        rRetry.set(cx - pw / 2, T + 278 * dp, cx + pw / 2, T + 334 * dp);
        rOMenu.set(cx - pw / 2, T + 346 * dp, cx + pw / 2, T + 394 * dp);
        float P = H / 2f - 128 * dp;
        rCardPause.set(cx - cw / 2, P, cx + cw / 2, P + 256 * dp);
        rResume.set(cx - pw / 2, P + 116 * dp, cx + pw / 2, P + 172 * dp);
        rPMenu.set(cx - pw / 2, P + 186 * dp, cx + pw / 2, P + 234 * dp);

        bgP.setShader(new LinearGradient(0, 0, 0, H, new int[]{0xFF100B2D, 0xFF070820, 0xFF020309},
                new float[]{0, 0.55f, 1}, Shader.TileMode.CLAMP));
        vigP.setShader(new RadialGradient(W / 2f, H / 2f, Math.max(W, H) * 0.78f,
                new int[]{0x00000000, 0x00000000, 0xA8000000}, new float[]{0, 0.58f, 1}, Shader.TileMode.CLAMP));
        goldShader = new LinearGradient(rBadge.left, 0, rBadge.right, 0, 0xFFFFEDB0, 0xFFFFB300, Shader.TileMode.CLAMP);
        titleSize = Math.min(58f, (W / dp) * 0.135f);
        rebuildSkin();
    }

    void rebuildSkin() {
        if (W == 0) return;
        int h = SKIN_HEAD[skin], t = SKIN_TAIL[skin];
        btnShader = new LinearGradient(rPlay.left, 0, rPlay.right, 0, h, t, Shader.TileMode.CLAMP);
        txt(tfBlack, titleSize, WHITE, Paint.Align.CENTER, 0.06f);
        float tw = text.measureText(TITLE) / 2f;
        titleShader = new LinearGradient(W / 2f - tw, 0, W / 2f + tw, 0,
                new int[]{h, WHITE, t}, new float[]{0, 0.5f, 1}, Shader.TileMode.CLAMP);
    }

    boolean unlocked(int k) { return SKIN_UNLOCK[k] <= Math.max(best[0], best[1]); }

    // ================================================================== game flow
    void newGame(long now) {
        layoutAll();
        len = 4;
        for (int i = 0; i < len; i++) {
            sx[i] = cols / 2 - i;
            sy[i] = rows / 2;
        }
        System.arraycopy(sx, 0, px, 0, len);
        System.arraycopy(sy, 0, py, 0, len);
        prevLen = len;
        dir = moveDir = 1;
        qn = 0;
        pendingGrow = 0;
        score = 0;
        shownScore = 0;
        combo = maxCombo = 1;
        eaten = 0;
        playTimeMs = 0;
        goldOn = false;
        stepMs = 150;
        started = false;
        newRecord = false;
        recordPlayed = false;
        unlockMsg = null;
        bulgeN = 0;
        shake = 0;
        spawnFood(now);
        state = COUNTDOWN;
        stateTime = now;
        cdLast = -1;
    }

    void startPlaying(long now) {
        if (!started) {
            lastStep = now;
            lastEat = now - 100000;
            foodSpawn = now;
            started = true;
        } else {
            long d = now - frozenAt;
            lastStep += d;
            lastEat += d;
            goldStart += d;
            goldEnd += d;
            foodSpawn += d;
        }
        state = PLAYING;
        stateTime = now;
        goTime = now;
        sfx.play(sfx.go, 0.7f);
        haptic(25, 140);
    }

    void pauseGame(long now) {
        if (state == PLAYING) frozenAt = now;
        state = PAUSED;
        stateTime = now;
    }

    void resumeGame(long now) {
        state = COUNTDOWN;
        stateTime = now;
        cdLast = -1;
    }

    void goMenu(long now) {
        state = MENU;
        stateTime = now;
        if (!unlocked(skin)) skin = 0;
        layoutAll();
    }

    boolean occupied(int x, int y) {
        for (int i = 0; i < len; i++) if (sx[i] == x && sy[i] == y) return true;
        return false;
    }

    boolean spawnFood(long now) {
        for (int tries = 0; tries < 300; tries++) {
            int x = rnd.nextInt(cols), y = rnd.nextInt(rows);
            if (!occupied(x, y) && !(goldOn && x == goldX && y == goldY)) {
                foodX = x;
                foodY = y;
                foodSpawn = now;
                return true;
            }
        }
        for (int y = 0; y < rows; y++)
            for (int x = 0; x < cols; x++)
                if (!occupied(x, y) && !(goldOn && x == goldX && y == goldY)) {
                    foodX = x;
                    foodY = y;
                    foodSpawn = now;
                    return true;
                }
        return false;
    }

    void spawnGold(long now) {
        for (int tries = 0; tries < 200; tries++) {
            int x = rnd.nextInt(cols), y = rnd.nextInt(rows);
            if (!occupied(x, y) && !(x == foodX && y == foodY)) {
                goldX = x;
                goldY = y;
                goldOn = true;
                goldStart = now;
                goldEnd = now + 6500;
                ring(cx(x), cy(y), GOLD, cell * 2.6f, now);
                return;
            }
        }
    }

    void queueDir(int d) {
        int last = qn > 0 ? q[qn - 1] : dir;
        if (d == last || (d + 2) % 4 == last || qn >= 3) return;
        q[qn++] = d;
        sfx.play(sfx.turn, 0.25f);
    }

    float cx(int x) { return bx + (x + 0.5f) * cell; }

    float cy(int y) { return by + (y + 0.5f) * cell; }

    void update(long now, float dt) {
        updateParticles(dt);
        shake = Math.max(0, shake - dt * 2.4f);
        shownScore += (score - shownScore) * Math.min(1f, dt * 12f);
        modeAnim += ((wrap ? 1 : 0) - modeAnim) * Math.min(1f, dt * 14f);

        if (state == COUNTDOWN) {
            long e = now - stateTime;
            int idx = (int) (e / 600);
            if (idx != cdLast) {
                cdLast = idx;
                if (idx < 3) {
                    sfx.play(sfx.tick, 0.6f);
                    haptic(8, 60);
                }
            }
            if (e >= 1800) startPlaying(now);
        } else if (state == PLAYING) {
            playTimeMs += dt * 1000f;
            if (goldOn && now > goldEnd) {
                goldOn = false;
                burst(cx(goldX), cy(goldY), 0xFF8A8FA8, 12, 120);
            }
            if (combo > 1 && now - lastEat > COMBO_WINDOW) combo = 1;
            int guard = 0;
            while (state == PLAYING && now - lastStep >= stepMs && guard++ < 4) {
                lastStep += stepMs;
                step(now);
            }
            if (state == PLAYING && now - lastStep > stepMs * 4) lastStep = now;
        } else if (state == OVER) {
            if (newRecord && !recordPlayed && now - deathTime > 800) {
                recordPlayed = true;
                sfx.play(sfx.record, 0.8f);
                burst(W / 2f, rBadge.centerY(), GOLD, 50, 320);
            }
        }
    }

    void step(long now) {
        if (qn > 0) {
            dir = q[0];
            q[0] = q[1];
            q[1] = q[2];
            qn--;
        }
        System.arraycopy(sx, 0, px, 0, len);
        System.arraycopy(sy, 0, py, 0, len);
        prevLen = len;
        int nx = sx[0] + DX[dir], ny = sy[0] + DY[dir];
        if (wrap) {
            if (nx < 0) nx = cols - 1;
            else if (nx >= cols) nx = 0;
            if (ny < 0) ny = rows - 1;
            else if (ny >= rows) ny = 0;
        } else if (nx < 0 || ny < 0 || nx >= cols || ny >= rows) {
            die(now);
            return;
        }
        boolean growing = pendingGrow > 0 && len < cap;
        int check = growing ? len : len - 1;
        for (int i = 0; i < check; i++)
            if (sx[i] == nx && sy[i] == ny) {
                die(now);
                return;
            }
        if (growing) {
            len++;
            pendingGrow--;
        }
        for (int i = len - 1; i > 0; i--) {
            sx[i] = sx[i - 1];
            sy[i] = sy[i - 1];
        }
        sx[0] = nx;
        sy[0] = ny;
        moveDir = dir;
        for (int k = 0; k < bulgeN; ) {
            bulge[k]++;
            if (bulge[k] > len + 1) bulge[k] = bulge[--bulgeN];
            else k++;
        }
        if (nx == foodX && ny == foodY) eat(now, false, nx, ny);
        else if (goldOn && nx == goldX && ny == goldY) eat(now, true, nx, ny);
    }

    void eat(long now, boolean gold, int x, int y) {
        float fx = cx(x), fy = cy(y);
        combo = (now - lastEat <= COMBO_WINDOW) ? Math.min(combo + 1, 8) : 1;
        lastEat = now;
        maxCombo = Math.max(maxCombo, combo);
        int gained = (gold ? 50 : 10) * combo;
        score += gained;
        eaten++;
        pendingGrow += gold ? 3 : 1;
        stepMs = Math.max(62f, stepMs - (gold ? 1.5f : 2.4f));
        int col = gold ? GOLD : SKIN_FOOD[skin];
        burst(fx, fy, col, gold ? 70 : 28, gold ? 430 : 290);
        burst(fx, fy, SKIN_HEAD[skin], gold ? 20 : 10, 180);
        ring(fx, fy, col, cell * (gold ? 3.4f : 2.1f), now);
        popup("+" + gained, fx, fy - cell * 0.6f, gold ? GOLD : WHITE, now);
        if (bulgeN < bulge.length) bulge[bulgeN++] = 0;
        if (gold) {
            goldOn = false;
            sfx.play(sfx.gold, 0.85f);
            haptic(35, 220);
            shake = Math.max(shake, 0.35f);
        } else {
            sfx.play(sfx.eat[Math.min(combo - 1, sfx.eat.length - 1)], 0.75f);
            haptic(12, 90);
            if (!spawnFood(now)) {
                die(now);
                return;
            }
            if (!goldOn && eaten >= 3 && rnd.nextFloat() < 0.2f) spawnGold(now);
        }
    }

    void die(long now) {
        state = OVER;
        stateTime = now;
        deathTime = now;
        frozenAt = now;
        shake = 1f;
        sfx.play(sfx.die, 0.9f);
        if (vib != null && vib.hasVibrator()) {
            try {
                vib.vibrate(VibrationEffect.createWaveform(new long[]{0, 70, 50, 140}, new int[]{0, 255, 0, 160}, -1));
            } catch (Exception ignored) {
            }
        }
        int stepI = Math.max(1, len / 40);
        for (int i = 0; i < len; i += stepI) {
            float f = len > 1 ? i / (float) (len - 1) : 0;
            burst(cx(sx[i]), cy(sy[i]), lerpColor(SKIN_HEAD[skin], SKIN_TAIL[skin], f), 6, 230);
        }
        burst(cx(sx[0]), cy(sy[0]), WHITE, 30, 380);
        ring(cx(sx[0]), cy(sy[0]), SKIN_HEAD[skin], cell * 5, now);
        int m = wrap ? 1 : 0;
        if (score > best[m]) {
            int oldMax = Math.max(best[0], best[1]);
            best[m] = score;
            newRecord = true;
            prefs.edit().putInt("best" + m, score).apply();
            int newMax = Math.max(best[0], best[1]);
            for (int k = 0; k < SKIN_UNLOCK.length; k++)
                if (SKIN_UNLOCK[k] > oldMax && SKIN_UNLOCK[k] <= newMax)
                    unlockMsg = "NUEVA SKIN DESBLOQUEADA: " + SKIN_NAME[k];
        }
    }

    void haptic(long ms, int amp) {
        if (vib == null || !vib.hasVibrator()) return;
        try {
            vib.vibrate(VibrationEffect.createOneShot(ms, Math.max(1, Math.min(255, amp))));
        } catch (Exception ignored) {
        }
    }

    // ================================================================== effects
    void burst(float x, float y, int color, int count, float speedDp) {
        for (int k = 0; k < count && pN < PM; k++) {
            double a = rnd.nextDouble() * Math.PI * 2;
            float sp = speedDp * dp * (0.2f + 0.8f * rnd.nextFloat());
            pX[pN] = x;
            pY[pN] = y;
            pVX[pN] = (float) Math.cos(a) * sp;
            pVY[pN] = (float) Math.sin(a) * sp;
            pML[pN] = pL[pN] = 0.35f + 0.65f * rnd.nextFloat();
            pS[pN] = (1.1f + 2.4f * rnd.nextFloat()) * dp;
            pC[pN] = color;
            pN++;
        }
    }

    void updateParticles(float dt) {
        float drag = (float) Math.pow(0.03, dt);
        for (int i = 0; i < pN; ) {
            pL[i] -= dt;
            if (pL[i] <= 0) {
                int l = --pN;
                pX[i] = pX[l];
                pY[i] = pY[l];
                pVX[i] = pVX[l];
                pVY[i] = pVY[l];
                pL[i] = pL[l];
                pML[i] = pML[l];
                pS[i] = pS[l];
                pC[i] = pC[l];
                continue;
            }
            pX[i] += pVX[i] * dt;
            pY[i] += pVY[i] * dt;
            pVX[i] *= drag;
            pVY[i] *= drag;
            i++;
        }
    }

    void ring(float x, float y, int color, float r, long now) {
        rgX[rgI] = x;
        rgY[rgI] = y;
        rgR[rgI] = r;
        rgC[rgI] = color;
        rgT[rgI] = now;
        rgI = (rgI + 1) % RN;
    }

    void popup(String s, float x, float y, int color, long now) {
        popS[popI] = s;
        popX[popI] = x;
        popY[popI] = y;
        popC[popI] = color;
        popT[popI] = now;
        popI = (popI + 1) % PN;
    }

    // ================================================================== drawing
    @Override
    protected void onDraw(Canvas c) {
        long now = SystemClock.uptimeMillis();
        float dt = lastFrame == 0 ? 0.016f : Math.min(0.05f, (now - lastFrame) / 1000f);
        lastFrame = now;
        if (W == 0 || sx == null) {
            if (running) postInvalidateOnAnimation();
            return;
        }
        update(now, dt);
        float ts = (now % 10000000L) / 1000f;
        drawBackground(c, ts);
        if (state == MENU) drawMenu(c, now, ts);
        else drawGame(c, now);
        if (running) postInvalidateOnAnimation();
    }

    void drawBackground(Canvas c, float ts) {
        c.drawRect(0, 0, W, H, bgP);
        drawGlow(c, W * (0.15f + 0.12f * sin(ts * 0.11f)), H * (0.22f + 0.06f * cos(ts * 0.09f)), W * 0.95f, SKIN_HEAD[skin], 0.13f);
        drawGlow(c, W * (0.9f + 0.08f * cos(ts * 0.13f)), H * (0.72f + 0.07f * sin(ts * 0.07f)), W * 1.05f, SKIN_TAIL[skin], 0.17f);
        drawGlow(c, W * (0.5f + 0.2f * sin(ts * 0.05f)), H * (0.5f + 0.1f * sin(ts * 0.08f)), W * 0.7f, SKIN_FOOD[skin], 0.05f);
        for (int i = 0; i < NS; i++) {
            float y = stY[i] - ts * stV[i];
            y = y - (float) Math.floor(y);
            float a = 0.12f + 0.4f * (0.5f + 0.5f * sin(ts * stF[i] + stP[i]));
            fill.setColor(alpha(WHITE, a));
            c.drawCircle(stX[i] * W, y * H, stS[i] * dp, fill);
        }
        c.drawRect(0, 0, W, H, vigP);
    }

    float renderT(long now) {
        if (!started) return 1f;
        long ref = state == PLAYING ? now : frozenAt;
        float t = (float) ((ref - lastStep) / stepMs);
        return t < 0 ? 0 : (t > 1 ? 1 : t);
    }

    void drawGame(Canvas c, long now) {
        float t = renderT(now);
        float sh = shake * shake * 11 * dp;
        c.save();
        if (sh > 0.2f) c.translate((rnd.nextFloat() * 2 - 1) * sh, (rnd.nextFloat() * 2 - 1) * sh);
        drawBoard(c);
        computeSnake(t);
        if (wrap) {
            c.save();
            c.clipRect(bx - 2 * dp, by - 2 * dp, bx + bw + 2 * dp, by + bh + 2 * dp);
        }
        drawFood(c, now);
        float dead = state == OVER ? Math.min(1f, (now - deathTime) / 700f) : 0f;
        float ang = (float) Math.atan2(DY[moveDir], DX[moveDir]);
        drawSnake(c, ptX, ptY, len, cell * 0.78f, 1f - dead * 0.45f, ang, true, t, now, dead,
                state == PLAYING, cell * 1.6f);
        if (wrap) c.restore();
        drawRings(c, now);
        drawParticles(c);
        drawPopups(c, now);
        c.restore();

        if (state == OVER && now - deathTime < 260) {
            fill.setColor(alpha(WHITE, 0.22f * (1 - (now - deathTime) / 260f)));
            c.drawRect(0, 0, W, H, fill);
        }
        drawHud(c, now);
        if (state == COUNTDOWN) drawCountdown(c, now);
        if (state == PLAYING && now - goTime < 650) drawGo(c, now);
        if (state == PAUSED) drawPause(c, now);
        if (state == OVER) drawOver(c, now);
    }

    void drawBoard(Canvas c) {
        float pad = 5 * dp, r = 16 * dp;
        int head = SKIN_HEAD[skin];
        fill.setColor(0x700A0E26);
        c.drawRoundRect(bx - pad, by - pad, bx + bw + pad, by + bh + pad, r, r, fill);
        dotP.setStrokeWidth(Math.max(2f, cell * 0.07f));
        dotP.setColor(0x1CFFFFFF);
        c.drawPoints(gridPts, 0, cap * 2, dotP);
        if (!wrap) {
            stroke.setStrokeWidth(9 * dp);
            stroke.setColor(alpha(head, 0.08f));
            c.drawRoundRect(bx - pad, by - pad, bx + bw + pad, by + bh + pad, r, r, stroke);
            stroke.setStrokeWidth(1.6f * dp);
            stroke.setColor(alpha(head, 0.6f));
            c.drawRoundRect(bx - pad, by - pad, bx + bw + pad, by + bh + pad, r, r, stroke);
        } else {
            stroke.setPathEffect(dash);
            stroke.setStrokeWidth(1.6f * dp);
            stroke.setColor(alpha(head, 0.45f));
            c.drawRoundRect(bx - pad, by - pad, bx + bw + pad, by + bh + pad, r, r, stroke);
            stroke.setPathEffect(null);
        }
    }

    void computeSnake(float t) {
        for (int i = 0; i < len; i++) {
            int j = i < prevLen ? i : prevLen - 1;
            float ax = px[j], ay = py[j], tx = sx[i], ty = sy[i];
            float ddx = tx - ax, ddy = ty - ay, gx, gy;
            if (ddx > 1.5f || ddx < -1.5f || ddy > 1.5f || ddy < -1.5f) {
                float stx = ddx > 1.5f ? -1 : (ddx < -1.5f ? 1 : ddx);
                float sty = ddy > 1.5f ? -1 : (ddy < -1.5f ? 1 : ddy);
                if (t < 0.5f) {
                    gx = ax + stx * t;
                    gy = ay + sty * t;
                } else {
                    gx = tx - stx * (1 - t);
                    gy = ty - sty * (1 - t);
                }
            } else {
                gx = ax + ddx * t;
                gy = ay + ddy * t;
            }
            ptX[i] = bx + (gx + 0.5f) * cell;
            ptY[i] = by + (gy + 0.5f) * cell;
        }
    }

    float bulgeMul(int i, float t) {
        float m = 1f;
        for (int k = 0; k < bulgeN; k++) {
            float d = Math.abs(i - (bulge[k] + t));
            if (d < 1.5f) m = Math.max(m, 1f + 0.4f * (1f - d / 1.5f));
        }
        return m;
    }

    void drawSnake(Canvas c, float[] xs, float[] ys, int n, float w, float alpha, float ang,
                   boolean useBulge, float t, long now, float dead, boolean tongue, float jump) {
        if (n <= 0) return;
        int head = SKIN_HEAD[skin], tail = SKIN_TAIL[skin];
        float j2 = jump * jump;

        glowPath.reset();
        glowPath.moveTo(xs[n - 1], ys[n - 1]);
        for (int i = n - 2; i >= 0; i--) {
            float dx = xs[i] - xs[i + 1], dy = ys[i] - ys[i + 1];
            if (dx * dx + dy * dy > j2) glowPath.moveTo(xs[i], ys[i]);
            else glowPath.lineTo(xs[i], ys[i]);
        }
        int mid = lerpColor(head, tail, 0.35f);
        if (dead > 0) mid = lerpColor(mid, DEAD, dead);
        stroke.setColor(alpha(mid, 0.09f * alpha));
        stroke.setStrokeWidth(w * 2.6f);
        c.drawPath(glowPath, stroke);
        stroke.setColor(alpha(mid, 0.15f * alpha));
        stroke.setStrokeWidth(w * 1.6f);
        c.drawPath(glowPath, stroke);

        float denom = Math.max(1, n - 1);
        for (int i = n - 1; i >= 1; i--) {
            float dx = xs[i - 1] - xs[i], dy = ys[i - 1] - ys[i];
            float f = i / denom;
            float wi = w * (1f - 0.42f * f);
            if (useBulge) wi *= bulgeMul(i, t);
            int col = lerpColor(head, tail, f);
            if (dead > 0) col = lerpColor(col, DEAD, dead * 0.85f);
            stroke.setColor(alpha(col, alpha));
            stroke.setStrokeWidth(wi);
            c.drawPoint(xs[i], ys[i], stroke);
            if (dx * dx + dy * dy <= j2) c.drawLine(xs[i], ys[i], xs[i - 1], ys[i - 1], stroke);
        }
        // glossy spine highlight
        stroke.setColor(alpha(WHITE, 0.22f * alpha * (1 - dead)));
        stroke.setStrokeWidth(w * 0.2f);
        c.save();
        c.translate(-w * 0.07f, -w * 0.09f);
        c.drawPath(glowPath, stroke);
        c.restore();

        // head
        float hx = xs[0], hy = ys[0];
        float hr = w * 0.62f * (useBulge ? bulgeMul(0, t) : 1f);
        float ux = (float) Math.cos(ang), uy = (float) Math.sin(ang), vx = -uy, vy = ux;
        drawGlow(c, hx, hy, hr * 3.6f, dead > 0 ? lerpColor(head, DEAD, dead) : head, 0.45f * alpha);
        if (tongue && (now % 2800) < 320) {
            float ph = (now % 2800) / 320f;
            float tl = hr * (0.7f + 0.6f * sin(ph * 3.1416f));
            float b0x = hx + ux * hr * 0.85f, b0y = hy + uy * hr * 0.85f;
            float tx = b0x + ux * tl, ty = b0y + uy * tl;
            stroke.setColor(alpha(0xFFFF3B6B, alpha));
            stroke.setStrokeWidth(hr * 0.13f);
            c.drawLine(b0x, b0y, tx, ty, stroke);
            c.drawLine(tx, ty, tx + (ux + vx * 0.7f) * tl * 0.35f, ty + (uy + vy * 0.7f) * tl * 0.35f, stroke);
            c.drawLine(tx, ty, tx + (ux - vx * 0.7f) * tl * 0.35f, ty + (uy - vy * 0.7f) * tl * 0.35f, stroke);
        }
        int hc = lerpColor(head, WHITE, 0.1f);
        if (dead > 0) hc = lerpColor(hc, DEAD, dead * 0.85f);
        drawSphere(c, hx, hy, hr, hc, alpha);

        boolean blink = (now % 3700) < 130;
        for (int s = -1; s <= 1; s += 2) {
            float ex = hx + ux * hr * 0.28f + vx * hr * 0.46f * s;
            float ey = hy + uy * hr * 0.28f + vy * hr * 0.46f * s;
            float er = hr * 0.27f;
            if (dead > 0) {
                stroke.setColor(alpha(0xFF0A0B1A, alpha));
                stroke.setStrokeWidth(hr * 0.11f);
                float e = er * 0.8f;
                c.drawLine(ex - e, ey - e, ex + e, ey + e, stroke);
                c.drawLine(ex - e, ey + e, ex + e, ey - e, stroke);
            } else if (blink) {
                stroke.setColor(alpha(0xFF0A0B1A, alpha));
                stroke.setStrokeWidth(hr * 0.11f);
                c.drawLine(ex - vx * er, ey - vy * er, ex + vx * er, ey + vy * er, stroke);
            } else {
                fill.setColor(alpha(WHITE, alpha));
                c.drawCircle(ex, ey, er, fill);
                fill.setColor(alpha(0xFF0A0B1A, alpha));
                c.drawCircle(ex + ux * er * 0.35f, ey + uy * er * 0.35f, er * 0.58f, fill);
                fill.setColor(alpha(WHITE, 0.9f * alpha));
                c.drawCircle(ex + ux * er * 0.15f - er * 0.2f, ey + uy * er * 0.15f - er * 0.22f, er * 0.2f, fill);
            }
        }
    }

    void drawFood(Canvas c, long now) {
        float fx = cx(foodX), fy = cy(foodY);
        float age = (now - foodSpawn) / 1000f;
        float sc = state == OVER ? 1f : easeOutBack(Math.min(1f, age / 0.45f));
        float pulse = 1f + 0.08f * sin(now * 0.007f);
        drawOrb(c, fx, fy, cell * 0.3f * sc * pulse, SKIN_FOOD[skin], now, 1f);

        if (goldOn) {
            float gx = cx(goldX), gy = cy(goldY);
            float rem = (goldEnd - now) / (float) (goldEnd - goldStart);
            if (state != PLAYING) rem = (goldEnd - frozenAt) / (float) (goldEnd - goldStart);
            rem = Math.max(0, Math.min(1, rem));
            float a = (rem * 6.5f < 1.6f && ((now / 110) % 2 == 0)) ? 0.35f : 1f;
            float gs = easeOutBack(Math.min(1f, (now - goldStart) / 450f));
            drawGlow(c, gx, gy, cell * 2.3f * gs, GOLD, 0.6f * a);
            buildStar(tmpPath, gx, gy, cell * 0.5f * gs, cell * 0.19f * gs, 4, now * 0.0022f);
            fill.setColor(alpha(GOLD, a));
            c.drawPath(tmpPath, fill);
            buildStar(tmpPath, gx, gy, cell * 0.26f * gs, cell * 0.1f * gs, 4, -now * 0.003f + 0.78f);
            fill.setColor(alpha(0xFFFFF6D6, a));
            c.drawPath(tmpPath, fill);
            stroke.setStrokeWidth(2.2f * dp);
            stroke.setColor(alpha(GOLD, 0.25f * a));
            float rr = cell * 0.78f;
            rTmp.set(gx - rr, gy - rr, gx + rr, gy + rr);
            c.drawOval(rTmp, stroke);
            stroke.setColor(alpha(GOLD, 0.95f * a));
            c.drawArc(rTmp, -90, 360 * rem, false, stroke);
        }
    }

    void drawOrb(Canvas c, float x, float y, float r, int color, long now, float alpha) {
        if (r <= 0.5f) return;
        drawGlow(c, x, y, r * 5.5f, color, 0.55f * alpha);
        drawSphere(c, x, y, r, color, alpha);
        for (int k = 0; k < 2; k++) {
            float a = now * 0.004f + k * 3.1416f;
            float ox = cos(a) * r * 2.0f, oy = sin(a) * r * 2.0f * 0.5f;
            fill.setColor(alpha(WHITE, 0.85f * alpha * (0.6f + 0.4f * sin(a * 2))));
            c.drawCircle(x + ox, y + oy, 1.4f * dp, fill);
        }
    }

    void drawSphere(Canvas c, float x, float y, float r, int color, float alpha) {
        Shader s = sphereCache.get(color);
        if (s == null) {
            s = new RadialGradient(-35, -38, 140,
                    new int[]{lerpColor(color, WHITE, 0.65f), color, lerpColor(color, 0xFF000000, 0.35f)},
                    new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP);
            sphereCache.put(color, s);
        }
        glowP.setShader(s);
        glowP.setAlpha((int) (255 * clamp01(alpha)));
        c.save();
        c.translate(x, y);
        c.scale(r / 100f, r / 100f);
        c.drawCircle(0, 0, 100, glowP);
        c.restore();
        glowP.setShader(null);
        fill.setColor(alpha(WHITE, 0.75f * alpha));
        c.drawCircle(x - r * 0.36f, y - r * 0.4f, r * 0.17f, fill);
    }

    void drawGlow(Canvas c, float x, float y, float r, int color, float a) {
        if (a <= 0.003f || r <= 1) return;
        int key = color | 0xFF000000;
        Shader s = glowCache.get(key);
        if (s == null) {
            s = new RadialGradient(0, 0, 100, new int[]{key, (key & 0xFFFFFF) | 0x55000000, key & 0xFFFFFF},
                    new float[]{0f, 0.28f, 1f}, Shader.TileMode.CLAMP);
            glowCache.put(key, s);
        }
        glowP.setShader(s);
        glowP.setAlpha((int) (255 * clamp01(a)));
        c.save();
        c.translate(x, y);
        c.scale(r / 100f, r / 100f);
        c.drawCircle(0, 0, 100, glowP);
        c.restore();
        glowP.setShader(null);
    }

    void buildStar(Path p, float x, float y, float ro, float ri, int pts, float rot) {
        p.reset();
        int n = pts * 2;
        for (int i = 0; i < n; i++) {
            float a = rot + i * 3.14159f / pts - 1.5708f;
            float r = (i % 2 == 0) ? ro : ri;
            float xx = x + cos(a) * r, yy = y + sin(a) * r;
            if (i == 0) p.moveTo(xx, yy);
            else p.lineTo(xx, yy);
        }
        p.close();
    }

    void drawRings(Canvas c, long now) {
        for (int i = 0; i < RN; i++) {
            float p = (now - rgT[i]) / 550f;
            if (rgT[i] == 0 || p < 0 || p >= 1) continue;
            float e = easeOutCubic(p);
            stroke.setStrokeWidth((3.5f * (1 - p) + 0.6f) * dp);
            stroke.setColor(alpha(rgC[i], (1 - p) * 0.9f));
            c.drawCircle(rgX[i], rgY[i], rgR[i] * e, stroke);
        }
    }

    void drawParticles(Canvas c) {
        for (int i = 0; i < pN; i++) {
            float a = pL[i] / pML[i];
            fill.setColor(alpha(pC[i], a * 0.22f));
            c.drawCircle(pX[i], pY[i], pS[i] * 2.6f * a + pS[i], fill);
            fill.setColor(alpha(pC[i], a));
            c.drawCircle(pX[i], pY[i], pS[i] * (0.4f + 0.6f * a), fill);
        }
    }

    void drawPopups(Canvas c, long now) {
        for (int i = 0; i < PN; i++) {
            if (popS[i] == null) continue;
            float p = (now - popT[i]) / 900f;
            if (p < 0 || p >= 1) continue;
            float s = p < 0.15f ? 0.6f + 0.6f * easeOutBack(p / 0.15f) : 1.2f - 0.2f * (p - 0.15f) / 0.85f;
            txt(tfBlack, 15 * s, alpha(popC[i], 1 - p * p), Paint.Align.CENTER, 0.05f);
            text.setShadowLayer(8 * dp, 0, 0, alpha(popC[i], 0.6f * (1 - p)));
            c.drawText(popS[i], popX[i], popY[i] - 44 * dp * easeOutCubic(p), text);
        }
        text.clearShadowLayer();
    }

    // ------------------------------------------------------------------ HUD
    void drawHud(Canvas c, long now) {
        float top = safeTop;
        int head = SKIN_HEAD[skin];
        txt(tfMed, 10, alpha(WHITE, 0.55f), Paint.Align.CENTER, 0.4f);
        c.drawText("PUNTOS", W / 2f, top + 22 * dp, text);
        txt(tfBlack, 38, WHITE, Paint.Align.CENTER, 0.02f);
        text.setShadowLayer(14 * dp, 0, 0, alpha(head, 0.75f));
        c.drawText(String.valueOf(Math.round(shownScore)), W / 2f, top + 62 * dp, text);
        text.clearShadowLayer();

        int m = wrap ? 1 : 0;
        boolean beating = score > best[m] || (state == OVER && newRecord);
        int shownBest = Math.max(best[m], score);
        txt(tfMed, 10, alpha(WHITE, 0.55f), Paint.Align.LEFT, 0.3f);
        c.drawText("RÉCORD", bx + 4 * dp, top + 34 * dp, text);
        txt(tfBold, 20, beating ? GOLD : WHITE, Paint.Align.LEFT, 0f);
        if (beating) text.setShadowLayer(10 * dp, 0, 0, alpha(GOLD, 0.7f));
        c.drawText(String.valueOf(shownBest), bx + 4 * dp, top + 58 * dp, text);
        text.clearShadowLayer();

        // pause button
        float pcx = rPause.centerX(), pcy = rPause.centerY(), pr = 20 * dp;
        float ps = pressed == B_PAUSE ? 0.92f : 1f;
        fill.setColor(0x16FFFFFF);
        c.drawCircle(pcx, pcy, pr * ps, fill);
        stroke.setStrokeWidth(1 * dp);
        stroke.setColor(0x30FFFFFF);
        c.drawCircle(pcx, pcy, pr * ps, stroke);
        stroke.setStrokeWidth(3.2f * dp);
        stroke.setColor(alpha(WHITE, 0.9f));
        c.drawLine(pcx - 4 * dp, pcy - 6 * dp, pcx - 4 * dp, pcy + 6 * dp, stroke);
        c.drawLine(pcx + 4 * dp, pcy - 6 * dp, pcx + 4 * dp, pcy + 6 * dp, stroke);

        // combo meter
        if (combo > 1 && state != OVER) {
            long ref = state == PLAYING ? now : frozenAt;
            float rem = clamp01(1f - (ref - lastEat) / (float) COMBO_WINDOW);
            float cw = 92 * dp, ch = 18 * dp, ccx = W / 2f, ccy = top + 80 * dp;
            int fc = SKIN_FOOD[skin];
            rTmp.set(ccx - cw / 2, ccy - ch / 2, ccx + cw / 2, ccy + ch / 2);
            fill.setColor(alpha(fc, 0.16f));
            c.drawRoundRect(rTmp, ch / 2, ch / 2, fill);
            rTmp.right = rTmp.left + cw * rem;
            fill.setColor(alpha(fc, 0.55f));
            c.drawRoundRect(rTmp, ch / 2, ch / 2, fill);
            txt(tfBlack, 10.5f, WHITE, Paint.Align.CENTER, 0.25f);
            drawTextC(c, "COMBO x" + combo, ccx, ccy, text);
        }
    }

    void drawCountdown(Canvas c, long now) {
        long e = now - stateTime;
        int idx = (int) (e / 600);
        if (idx > 2) return;
        float p = (e % 600) / 600f;
        float ccx = bx + bw / 2, ccy = by + bh / 2;
        fill.setColor(0x55050612);
        c.drawRect(bx, by, bx + bw, by + bh, fill);
        float sc = 1.6f - 0.6f * easeOutCubic(Math.min(1, p * 1.6f));
        float a = p < 0.7f ? 1f : 1f - (p - 0.7f) / 0.3f;
        drawGlow(c, ccx, ccy, 120 * dp, SKIN_HEAD[skin], 0.35f * a);
        txt(tfBlack, 110, alpha(WHITE, a), Paint.Align.CENTER, 0f);
        text.setShadowLayer(24 * dp, 0, 0, alpha(SKIN_HEAD[skin], a));
        c.save();
        c.scale(sc, sc, ccx, ccy);
        drawTextC(c, String.valueOf(3 - idx), ccx, ccy, text);
        c.restore();
        text.clearShadowLayer();
        txt(tfMed, 13, alpha(WHITE, 0.7f), Paint.Align.CENTER, 0.2f);
        c.drawText(started ? "PREPÁRATE" : "DESLIZA PARA GIRAR", ccx, ccy + 100 * dp, text);
    }

    void drawGo(Canvas c, long now) {
        float p = (now - goTime) / 650f;
        float ccx = bx + bw / 2, ccy = by + bh / 2;
        float a = 1f - p;
        txt(tfBlack, 72, alpha(WHITE, a), Paint.Align.CENTER, 0.08f);
        text.setShadowLayer(24 * dp, 0, 0, alpha(SKIN_HEAD[skin], a));
        c.save();
        float s = 0.8f + 0.7f * easeOutCubic(p);
        c.scale(s, s, ccx, ccy);
        drawTextC(c, "¡YA!", ccx, ccy, text);
        c.restore();
        text.clearShadowLayer();
    }

    void drawCard(Canvas c, RectF r, float a) {
        int head = SKIN_HEAD[skin];
        drawGlow(c, r.centerX(), r.centerY(), r.width() * 0.95f, head, 0.14f * a);
        float rad = 28 * dp;
        fill.setColor(alpha(0xFF0F1330, 0.94f * a));
        c.drawRoundRect(r, rad, rad, fill);
        stroke.setStrokeWidth(1 * dp);
        stroke.setColor(alpha(WHITE, 0.14f * a));
        c.drawRoundRect(r, rad, rad, stroke);
        stroke.setStrokeWidth(3 * dp);
        stroke.setColor(alpha(head, a));
        c.drawLine(r.centerX() - 26 * dp, r.top + 1.5f * dp, r.centerX() + 26 * dp, r.top + 1.5f * dp, stroke);
    }

    void drawPause(Canvas c, long now) {
        float p = clamp01((now - stateTime) / 280f);
        float e = easeOutCubic(p);
        fill.setColor(alpha(0xFF04050E, 0.72f * e));
        c.drawRect(0, 0, W, H, fill);
        c.save();
        c.translate(0, (1 - e) * 40 * dp);
        drawCard(c, rCardPause, e);
        float T = rCardPause.top;
        txt(tfBlack, 30, alpha(WHITE, e), Paint.Align.CENTER, 0.18f);
        text.setShadowLayer(14 * dp, 0, 0, alpha(SKIN_HEAD[skin], 0.6f * e));
        c.drawText("PAUSA", W / 2f, T + 62 * dp, text);
        text.clearShadowLayer();
        txt(tfLight, 13, alpha(WHITE, 0.6f * e), Paint.Align.CENTER, 0.1f);
        c.drawText("Tómate un respiro", W / 2f, T + 90 * dp, text);
        drawButton(c, rResume, "CONTINUAR", true, true, B_RESUME, e, now);
        drawButton(c, rPMenu, "MENÚ", false, true, B_PMENU, e, now);
        c.restore();
    }

    void drawOver(Canvas c, long now) {
        long el = now - deathTime;
        fill.setColor(alpha(0xFF04050E, 0.75f * clamp01(el / 600f)));
        c.drawRect(0, 0, W, H, fill);
        float p = clamp01((el - 550) / 450f);
        if (p <= 0) return;
        float e = easeOutCubic(p);
        int head = SKIN_HEAD[skin];
        c.save();
        c.translate(0, (1 - e) * 50 * dp);
        drawCard(c, rCardOver, e);
        float T = rCardOver.top, cx = W / 2f;
        txt(tfBold, 13, alpha(head, e), Paint.Align.CENTER, 0.42f);
        c.drawText("FIN DEL JUEGO", cx, T + 48 * dp, text);

        float cu = easeOutCubic(clamp01((el - 700) / 900f));
        txt(tfBlack, 66, alpha(WHITE, e), Paint.Align.CENTER, 0.02f);
        text.setShadowLayer(20 * dp, 0, 0, alpha(newRecord ? GOLD : head, 0.7f * e));
        c.drawText(String.valueOf(Math.round(score * cu)), cx, T + 124 * dp, text);
        text.clearShadowLayer();

        int m = wrap ? 1 : 0;
        if (newRecord) {
            float bp = clamp01((el - 800) / 350f);
            float s = easeOutBack(bp) * (1f + 0.04f * sin(now * 0.008f));
            c.save();
            c.scale(s, s, rBadge.centerX(), rBadge.centerY());
            drawGlow(c, rBadge.centerX(), rBadge.centerY(), rBadge.width() * 0.8f, GOLD, 0.35f * e);
            fill.setShader(goldShader);
            fill.setAlpha((int) (255 * e));
            c.drawRoundRect(rBadge, rBadge.height() / 2, rBadge.height() / 2, fill);
            fill.setShader(null);
            drawShimmer(c, rBadge, now, 2200);
            txt(tfBlack, 12, alpha(0xFF2A1800, e), Paint.Align.CENTER, 0.22f);
            drawTextC(c, "¡NUEVO RÉCORD!", rBadge.centerX(), rBadge.centerY(), text);
            c.restore();
        } else {
            txt(tfMed, 13, alpha(WHITE, 0.6f * e), Paint.Align.CENTER, 0.25f);
            drawTextC(c, "RÉCORD  " + best[m], cx, rBadge.centerY(), text);
        }

        // stats
        float colW = rCardOver.width() / 3f;
        int secs = (int) (playTimeMs / 1000);
        String[] vals = {String.valueOf(len), "x" + maxCombo, String.format(Locale.US, "%d:%02d", secs / 60, secs % 60)};
        String[] labs = {"LONGITUD", "COMBO MÁX", "TIEMPO"};
        for (int i = 0; i < 3; i++) {
            float x = rCardOver.left + colW * (i + 0.5f);
            txt(tfBold, 19, alpha(WHITE, e), Paint.Align.CENTER, 0f);
            c.drawText(vals[i], x, T + 214 * dp, text);
            txt(tfMed, 9, alpha(WHITE, 0.45f * e), Paint.Align.CENTER, 0.3f);
            c.drawText(labs[i], x, T + 234 * dp, text);
            if (i > 0) {
                stroke.setStrokeWidth(1 * dp);
                stroke.setColor(alpha(WHITE, 0.1f * e));
                float lx = rCardOver.left + colW * i;
                c.drawLine(lx, T + 196 * dp, lx, T + 236 * dp, stroke);
            }
        }
        if (unlockMsg != null) {
            txt(tfBold, 10.5f, alpha(GOLD, e * (0.75f + 0.25f * sin(now * 0.006f))), Paint.Align.CENTER, 0.15f);
            c.drawText(unlockMsg, cx, T + 262 * dp, text);
        }
        drawButton(c, rRetry, "REINTENTAR", true, true, B_RETRY, e, now);
        drawButton(c, rOMenu, "MENÚ", false, true, B_OMENU, e, now);
        c.restore();
    }

    void drawShimmer(Canvas c, RectF r, long now, long period) {
        float ph = (now % period) / (float) period;
        if (ph > 0.6f) return;
        float x = r.left - 90 * dp + (ph / 0.6f) * (r.width() + 90 * dp);
        c.save();
        tmpPath.reset();
        tmpPath.addRoundRect(r, r.height() / 2, r.height() / 2, Path.Direction.CW);
        c.clipPath(tmpPath);
        shimmerM.setTranslate(x, 0);
        shimmerShader.setLocalMatrix(shimmerM);
        fill.setShader(shimmerShader);
        fill.setAlpha(255);
        c.drawRect(r, fill);
        fill.setShader(null);
        c.restore();
    }

    void drawButton(Canvas c, RectF r, String label, boolean primary, boolean enabled, int id, float a, long now) {
        float s = pressed == id ? 0.95f : 1f;
        c.save();
        c.scale(s, s, r.centerX(), r.centerY());
        float rad = r.height() / 2;
        if (primary && enabled) {
            drawGlow(c, r.centerX(), r.centerY() + 6 * dp, r.width() * 0.62f, SKIN_HEAD[skin],
                    (0.22f + 0.06f * sin(now * 0.004f)) * a);
            fill.setShader(btnShader);
            fill.setAlpha((int) (255 * a));
            c.drawRoundRect(r, rad, rad, fill);
            fill.setShader(null);
            c.save();
            c.clipRect(r.left, r.top, r.right, r.centerY());
            fill.setColor(alpha(WHITE, 0.14f * a));
            c.drawRoundRect(r, rad, rad, fill);
            c.restore();
            drawShimmer(c, r, now, 3200);
            txt(tfBlack, 17, alpha(0xFF0A0B1A, a), Paint.Align.CENTER, 0.2f);
        } else if (primary) {
            fill.setColor(alpha(WHITE, 0.08f * a));
            c.drawRoundRect(r, rad, rad, fill);
            stroke.setStrokeWidth(1 * dp);
            stroke.setColor(alpha(WHITE, 0.14f * a));
            c.drawRoundRect(r, rad, rad, stroke);
            txt(tfBlack, 16, alpha(WHITE, 0.35f * a), Paint.Align.CENTER, 0.2f);
        } else {
            fill.setColor(alpha(WHITE, 0.06f * a));
            c.drawRoundRect(r, rad, rad, fill);
            stroke.setStrokeWidth(1 * dp);
            stroke.setColor(alpha(WHITE, 0.2f * a));
            c.drawRoundRect(r, rad, rad, stroke);
            txt(tfBold, 14, alpha(WHITE, 0.85f * a), Paint.Align.CENTER, 0.2f);
        }
        drawTextC(c, label, r.centerX(), r.centerY(), text);
        c.restore();
    }

    // ------------------------------------------------------------------ menu
    void drawMenu(Canvas c, long now, float ts) {
        float ap = clamp01((now - stateTime) / 450f);
        int head = SKIN_HEAD[skin], tail = SKIN_TAIL[skin];
        float cx = W / 2f;
        float titleY = safeTop + Math.max(72 * dp, H * 0.14f);
        float chipY = titleY + 64 * dp;
        float skinC = rSkinL.centerY();
        float demoTop = chipY + 36 * dp, demoBot = skinC - 56 * dp;

        if (demoBot - demoTop > 50 * dp) drawMenuSnake(c, now, ts, ap, demoTop, demoBot);
        drawParticles(c);

        // title
        txt(tfBlack, titleSize, WHITE, Paint.Align.CENTER, 0.06f);
        text.setShader(titleShader);
        text.setShadowLayer(18 * dp, 0, 0, alpha(head, 0.75f * ap));
        text.setAlpha((int) (255 * ap));
        c.drawText(TITLE, cx, titleY, text);
        text.setShader(null);
        text.clearShadowLayer();
        txt(tfLight, 12, alpha(WHITE, 0.7f * ap), Paint.Align.CENTER, 0.55f);
        String sub = "NEON  EDITION";
        c.drawText(sub, cx, titleY + 28 * dp, text);
        float sw = text.measureText(sub) / 2 + 12 * dp;
        stroke.setStrokeWidth(1 * dp);
        stroke.setColor(alpha(head, 0.55f * ap));
        c.drawLine(cx - sw - 34 * dp, titleY + 23.5f * dp, cx - sw, titleY + 23.5f * dp, stroke);
        stroke.setColor(alpha(tail, 0.75f * ap));
        c.drawLine(cx + sw, titleY + 23.5f * dp, cx + sw + 34 * dp, titleY + 23.5f * dp, stroke);

        // best chip
        String bs = String.valueOf(best[wrap ? 1 : 0]);
        txt(tfBold, 15, WHITE, Paint.Align.LEFT, 0f);
        float vw = text.measureText(bs);
        txt(tfMed, 11, WHITE, Paint.Align.LEFT, 0.3f);
        float lw = text.measureText("RÉCORD");
        float chipW = 30 * dp + lw + 10 * dp + vw + 20 * dp;
        rTmp.set(cx - chipW / 2, chipY - 17 * dp, cx + chipW / 2, chipY + 17 * dp);
        fill.setColor(alpha(WHITE, 0.07f * ap));
        c.drawRoundRect(rTmp, 17 * dp, 17 * dp, fill);
        stroke.setStrokeWidth(1 * dp);
        stroke.setColor(alpha(WHITE, 0.15f * ap));
        c.drawRoundRect(rTmp, 17 * dp, 17 * dp, stroke);
        buildStar(tmpPath, rTmp.left + 19 * dp, chipY, 7 * dp, 3 * dp, 5, 0);
        fill.setColor(alpha(GOLD, ap));
        c.drawPath(tmpPath, fill);
        txt(tfMed, 11, alpha(WHITE, 0.6f * ap), Paint.Align.LEFT, 0.3f);
        drawTextC(c, "RÉCORD", rTmp.left + 32 * dp, chipY, text);
        txt(tfBold, 15, alpha(WHITE, ap), Paint.Align.LEFT, 0f);
        drawTextC(c, bs, rTmp.left + 32 * dp + lw + 10 * dp, chipY, text);

        // skin selector
        boolean unl = unlocked(skin);
        txt(tfMed, 10, alpha(WHITE, 0.45f * ap), Paint.Align.CENTER, 0.45f);
        drawTextC(c, "SKIN", cx, skinC - 38 * dp, text);
        txt(tfBlack, 22, alpha(unl ? head : 0xFF8890A8, ap), Paint.Align.CENTER, 0.14f);
        if (unl) text.setShadowLayer(12 * dp, 0, 0, alpha(head, 0.6f * ap));
        drawTextC(c, SKIN_NAME[skin], cx, skinC - 6 * dp, text);
        float nameW = text.measureText(SKIN_NAME[skin]);
        text.clearShadowLayer();
        if (!unl) drawLock(c, cx - nameW / 2 - 18 * dp, skinC - 7 * dp, 0xFF8890A8, ap);
        for (int k = 0; k < 9; k++) {
            float f = k / 8f;
            int col = lerpColor(head, tail, f);
            if (!unl) col = lerpColor(col, 0xFF3A3F55, 0.7f);
            float r = (4.6f - 2f * f) * dp * (1f + 0.18f * sin(ts * 5 - k * 0.6f));
            fill.setColor(alpha(col, ap));
            c.drawCircle(cx - 48 * dp + k * 12 * dp, skinC + 18 * dp, r, fill);
        }
        if (!unl) {
            txt(tfMed, 11, alpha(WHITE, 0.55f * ap), Paint.Align.CENTER, 0.05f);
            drawTextC(c, "Consigue " + SKIN_UNLOCK[skin] + " pts para desbloquear", cx, skinC + 40 * dp, text);
        } else {
            for (int k = 0; k < SKIN_NAME.length; k++) {
                float dx = cx + (k - (SKIN_NAME.length - 1) / 2f) * 11 * dp;
                fill.setColor(alpha(k == skin ? head : WHITE, (k == skin ? 1f : 0.2f) * ap));
                c.drawCircle(dx, skinC + 40 * dp, (k == skin ? 3f : 2.2f) * dp, fill);
            }
        }
        drawArrow(c, rSkinL, -1, ap, B_SKIN_L);
        drawArrow(c, rSkinR, 1, ap, B_SKIN_R);

        // mode segmented control
        float rad = rModeAll.height() / 2;
        fill.setColor(alpha(WHITE, 0.06f * ap));
        c.drawRoundRect(rModeAll, rad, rad, fill);
        stroke.setStrokeWidth(1 * dp);
        stroke.setColor(alpha(WHITE, 0.13f * ap));
        c.drawRoundRect(rModeAll, rad, rad, stroke);
        float hw = rModeAll.width() / 2;
        float il = rModeAll.left + 4 * dp + modeAnim * hw;
        rTmp.set(il, rModeAll.top + 4 * dp, il + hw - 8 * dp, rModeAll.bottom - 4 * dp);
        float ir = rTmp.height() / 2;
        fill.setColor(alpha(head, 0.2f * ap));
        c.drawRoundRect(rTmp, ir, ir, fill);
        stroke.setColor(alpha(head, 0.8f * ap));
        stroke.setStrokeWidth(1.2f * dp);
        c.drawRoundRect(rTmp, ir, ir, stroke);
        txt(tfBold, 13, alpha(WHITE, (0.45f + 0.55f * (1 - modeAnim)) * ap), Paint.Align.CENTER, 0.15f);
        drawTextC(c, "CLÁSICO", rModeC.centerX(), rModeC.centerY(), text);
        txt(tfBold, 13, alpha(WHITE, (0.45f + 0.55f * modeAnim) * ap), Paint.Align.CENTER, 0.15f);
        drawTextC(c, "INFINITO", rModeI.centerX(), rModeI.centerY(), text);
        txt(tfLight, 11.5f, alpha(WHITE, 0.55f * ap), Paint.Align.CENTER, 0.05f);
        drawTextC(c, wrap ? "Atraviesa los bordes del tablero" : "Los muros son letales",
                cx, rModeAll.bottom + 18 * dp, text);

        drawButton(c, rPlay, unl ? "JUGAR" : "BLOQUEADA", true, unl, B_PLAY, ap, now);

        // sound toggle
        float scx = rSound.centerX(), scy = rSound.centerY(), sr = 20 * dp * (pressed == B_SOUND ? 0.92f : 1f);
        fill.setColor(alpha(WHITE, 0.07f * ap));
        c.drawCircle(scx, scy, sr, fill);
        stroke.setStrokeWidth(1 * dp);
        stroke.setColor(alpha(WHITE, 0.16f * ap));
        c.drawCircle(scx, scy, sr, stroke);
        drawSpeaker(c, scx - 2 * dp, scy, sfx.on, ap);

        txt(tfLight, 10, alpha(WHITE, 0.35f * ap), Paint.Align.CENTER, 0.2f);
        c.drawText("DESLIZA PARA GIRAR  ·  v1.0", cx, H - safeBottom - 24 * dp, text);
    }

    void drawMenuSnake(Canvas c, long now, float ts, float ap, float top, float bottom) {
        int n = 34;
        float midY = (top + bottom) / 2, ry = (bottom - top) * 0.36f, rx = W * 0.34f;
        for (int i = 0; i < n; i++) {
            float tt = ts * 0.9f - i * 0.05f;
            demoX[i] = W / 2f + rx * sin(tt * 0.8f) * cos(tt * 0.23f);
            demoY[i] = midY + ry * sin(tt * 1.6f + 0.5f);
        }
        float ft = ts * 0.9f + 0.55f;
        float fx = W / 2f + rx * sin(ft * 0.8f) * cos(ft * 0.23f), fy = midY + ry * sin(ft * 1.6f + 0.5f);
        drawOrb(c, fx, fy, 6 * dp * (1f + 0.08f * sin(now * 0.007f)), SKIN_FOOD[skin], now, ap);
        float ang = (float) Math.atan2(demoY[0] - demoY[1], demoX[0] - demoX[1]);
        drawSnake(c, demoX, demoY, n, 17 * dp, ap, ang, false, 0, now, 0, true, 1e9f);
    }

    void drawArrow(Canvas c, RectF r, int d, float a, int id) {
        float s = pressed == id ? 0.9f : 1f;
        float x = r.centerX(), y = r.centerY(), rr = 20 * dp * s;
        fill.setColor(alpha(WHITE, 0.06f * a));
        c.drawCircle(x, y, rr, fill);
        stroke.setStrokeWidth(1 * dp);
        stroke.setColor(alpha(WHITE, 0.15f * a));
        c.drawCircle(x, y, rr, stroke);
        stroke.setStrokeWidth(2.4f * dp);
        stroke.setColor(alpha(WHITE, 0.9f * a));
        float k = 5 * dp;
        c.drawLine(x + k * 0.5f * -d + d * k * 0.2f, y - k, x + d * k * 0.7f, y, stroke);
        c.drawLine(x + d * k * 0.7f, y, x + k * 0.5f * -d + d * k * 0.2f, y + k, stroke);
    }

    void drawLock(Canvas c, float x, float y, int col, float a) {
        float s = 1 * dp;
        fill.setColor(alpha(col, a));
        rTmp.set(x - 6 * s, y - 2 * s, x + 6 * s, y + 7 * s);
        c.drawRoundRect(rTmp, 2 * s, 2 * s, fill);
        stroke.setStrokeWidth(1.8f * s);
        stroke.setColor(alpha(col, a));
        rTmp.set(x - 4 * s, y - 8 * s, x + 4 * s, y + 2 * s);
        c.drawArc(rTmp, 180, 180, false, stroke);
        c.drawLine(x - 4 * s, y - 3 * s, x - 4 * s, y - 1 * s, stroke);
        c.drawLine(x + 4 * s, y - 3 * s, x + 4 * s, y - 1 * s, stroke);
    }

    void drawSpeaker(Canvas c, float x, float y, boolean on, float a) {
        float s = 6.5f * dp;
        tmpPath.reset();
        tmpPath.moveTo(x - s, y - s * 0.42f);
        tmpPath.lineTo(x - s * 0.4f, y - s * 0.42f);
        tmpPath.lineTo(x + s * 0.25f, y - s);
        tmpPath.lineTo(x + s * 0.25f, y + s);
        tmpPath.lineTo(x - s * 0.4f, y + s * 0.42f);
        tmpPath.lineTo(x - s, y + s * 0.42f);
        tmpPath.close();
        fill.setColor(alpha(WHITE, 0.9f * a));
        c.drawPath(tmpPath, fill);
        stroke.setStrokeWidth(1.6f * dp);
        stroke.setColor(alpha(WHITE, 0.9f * a));
        if (on) {
            for (int k = 1; k <= 2; k++) {
                float rr = s * (0.45f + 0.45f * k);
                rTmp.set(x + s * 0.25f - rr, y - rr, x + s * 0.25f + rr, y + rr);
                c.drawArc(rTmp, -45, 90, false, stroke);
            }
        } else {
            float ox = x + s * 0.95f, e = s * 0.45f;
            c.drawLine(ox - e, y - e, ox + e, y + e, stroke);
            c.drawLine(ox - e, y + e, ox + e, y - e, stroke);
        }
    }

    // ================================================================== input
    int hit(float x, float y, long now) {
        switch (state) {
            case MENU:
                if (grow(rSound, 6).contains(x, y)) return B_SOUND;
                if (grow(rSkinL, 10).contains(x, y)) return B_SKIN_L;
                if (grow(rSkinR, 10).contains(x, y)) return B_SKIN_R;
                if (rModeC.contains(x, y)) return B_MODE_C;
                if (rModeI.contains(x, y)) return B_MODE_I;
                if (grow(rPlay, 6).contains(x, y)) return B_PLAY;
                return B_NONE;
            case PLAYING:
            case COUNTDOWN:
                return grow(rPause, 10).contains(x, y) ? B_PAUSE : B_NONE;
            case PAUSED:
                if (now - stateTime < 200) return B_NONE;
                if (rResume.contains(x, y)) return B_RESUME;
                if (rPMenu.contains(x, y)) return B_PMENU;
                return B_NONE;
            case OVER:
                if (now - deathTime < 950) return B_NONE;
                if (rRetry.contains(x, y)) return B_RETRY;
                if (rOMenu.contains(x, y)) return B_OMENU;
                return B_NONE;
        }
        return B_NONE;
    }

    RectF grow(RectF r, float d) {
        rTmp.set(r.left - d * dp, r.top - d * dp, r.right + d * dp, r.bottom + d * dp);
        return rTmp;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX(), y = e.getY();
        long now = SystemClock.uptimeMillis();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                swX = x;
                swY = y;
                pressed = hit(x, y, now);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (pressed == B_NONE && (state == PLAYING || state == COUNTDOWN)) {
                    float ddx = x - swX, ddy = y - swY, th = 22 * dp;
                    if (Math.abs(ddx) > th || Math.abs(ddy) > th) {
                        int d = Math.abs(ddx) > Math.abs(ddy) ? (ddx > 0 ? 1 : 3) : (ddy > 0 ? 2 : 0);
                        if (state == PLAYING) queueDir(d);
                        swX = x;
                        swY = y;
                    }
                } else if (pressed != B_NONE && hit(x, y, now) != pressed) {
                    pressed = B_NONE;
                }
                return true;
            case MotionEvent.ACTION_UP:
                int p = pressed;
                pressed = B_NONE;
                if (p != B_NONE && hit(x, y, now) == p) onButton(p, now);
                return true;
            case MotionEvent.ACTION_CANCEL:
                pressed = B_NONE;
                return true;
        }
        return super.onTouchEvent(e);
    }

    void onButton(int id, long now) {
        switch (id) {
            case B_PLAY:
                if (unlocked(skin)) {
                    sfx.play(sfx.click, 0.6f);
                    haptic(15, 100);
                    newGame(now);
                } else {
                    sfx.play(sfx.deny, 0.6f);
                    haptic(40, 120);
                }
                break;
            case B_SKIN_L:
            case B_SKIN_R:
                skin = (skin + (id == B_SKIN_L ? -1 : 1) + SKIN_NAME.length) % SKIN_NAME.length;
                if (unlocked(skin)) prefs.edit().putInt("skin", skin).apply();
                sfx.play(sfx.click, 0.5f, unlocked(skin) ? 1f : 0.7f);
                haptic(8, 70);
                rebuildSkin();
                burst(W / 2f, rSkinL.centerY() + 18 * dp, SKIN_HEAD[skin], 18, 160);
                break;
            case B_MODE_C:
            case B_MODE_I:
                boolean nw = id == B_MODE_I;
                if (nw != wrap) {
                    wrap = nw;
                    prefs.edit().putBoolean("wrap", wrap).apply();
                    sfx.play(sfx.click, 0.5f);
                    haptic(8, 70);
                }
                break;
            case B_SOUND:
                sfx.on = !sfx.on;
                prefs.edit().putBoolean("sound", sfx.on).apply();
                sfx.play(sfx.click, 0.5f);
                haptic(8, 70);
                break;
            case B_PAUSE:
                sfx.play(sfx.click, 0.5f);
                pauseGame(now);
                break;
            case B_RESUME:
                sfx.play(sfx.click, 0.5f);
                resumeGame(now);
                break;
            case B_PMENU:
            case B_OMENU:
                sfx.play(sfx.click, 0.5f);
                goMenu(now);
                break;
            case B_RETRY:
                sfx.play(sfx.click, 0.6f);
                haptic(15, 100);
                newGame(now);
                break;
        }
    }

    // ================================================================== helpers
    Paint txt(Typeface tf, float sizeDp, int color, Paint.Align al, float spacing) {
        text.setShader(null);
        text.clearShadowLayer();
        text.setTypeface(tf);
        text.setTextSize(sizeDp * dp);
        text.setColor(color);
        text.setTextAlign(al);
        text.setLetterSpacing(spacing);
        return text;
    }

    static void drawTextC(Canvas c, String s, float x, float cy, Paint p) {
        c.drawText(s, x, cy - (p.descent() + p.ascent()) / 2f, p);
    }

    static float sin(float x) { return (float) Math.sin(x); }

    static float cos(float x) { return (float) Math.cos(x); }

    static float clamp01(float v) { return v < 0 ? 0 : (v > 1 ? 1 : v); }

    static float easeOutCubic(float p) {
        float q = 1 - p;
        return 1 - q * q * q;
    }

    static float easeOutBack(float p) {
        float c1 = 1.70158f, c3 = c1 + 1, q = p - 1;
        return 1 + c3 * q * q * q + c1 * q * q;
    }

    static int alpha(int color, float a) {
        int al = (int) (Color.alpha(color) * clamp01(a));
        return (color & 0xFFFFFF) | (al << 24);
    }

    static int lerpColor(int a, int b, float f) {
        f = clamp01(f);
        int ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF, aa = (a >>> 24);
        int br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF, ba = (b >>> 24);
        return ((int) (aa + (ba - aa) * f) << 24) | ((int) (ar + (br - ar) * f) << 16)
                | ((int) (ag + (bg - ag) * f) << 8) | (int) (ab + (bb - ab) * f);
    }
}
