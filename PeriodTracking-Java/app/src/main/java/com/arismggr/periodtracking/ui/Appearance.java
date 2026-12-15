package com.arismggr.periodtracking.ui;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Path;

import androidx.annotation.DrawableRes;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.annotation.StyleRes;
import androidx.core.graphics.PathParser;

import com.arismggr.periodtracking.R;
import com.arismggr.periodtracking.data.AppStore;
import com.arismggr.periodtracking.data.DayEntry;
import com.arismggr.periodtracking.data.Settings;

/**
 * The look the user picks in Settings: the colour and shape of period markers, and the character
 * that greets them on the home page. Ids match {@link Settings#MARKER_COLORS},
 * {@link Settings#MARKER_SHAPES} and {@link Settings#CHARACTERS}.
 */
public final class Appearance {
    private Appearance() {}

    /** Background colour the soft fertile shades are mixed with (R.color.bg). */
    private static final int BG = 0xFF0D0D0D;

    // ----- Colours -----

    /** Light, medium and heavy flow shades of one marker colour. */
    public static final class Palette {
        public final int light;
        public final int medium;
        public final int heavy;

        Palette(int light, int medium, int heavy) {
            this.light = light;
            this.medium = medium;
            this.heavy = heavy;
        }

        int flow(String flow) {
            if (DayEntry.FLOW_LIGHT.equals(flow)) return light;
            if (DayEntry.FLOW_HEAVY.equals(flow)) return heavy;
            return medium;
        }

        /** The shaded fertile window: the colour faded into the background. */
        int fertile() {
            return blend(medium, BG, 0.2f);
        }

        int ovulation() {
            return blend(medium, BG, 0.33f);
        }
    }

    public static Palette palette(String colorId) {
        switch (colorId) {
            case "pink": return new Palette(0xFFF48FB1, 0xFFE91E63, 0xFF880E4F);
            case "purple": return new Palette(0xFFCE93D8, 0xFF9C27B0, 0xFF4A148C);
            case "blue": return new Palette(0xFF90CAF9, 0xFF1E88E5, 0xFF0D47A1);
            case "teal": return new Palette(0xFF80CBC4, 0xFF00897B, 0xFF004D40);
            case "orange": return new Palette(0xFFFFB74D, 0xFFF57C00, 0xFFBF360C);
            default: return new Palette(0xFFE57373, 0xFFD32F2F, 0xFF8E0000);
        }
    }

    /**
     * Lays the chosen accent colour over the app theme. Call in an activity's onCreate before
     * super.onCreate, so every view, chip, switch and button picks it up.
     */
    public static void applyTheme(Activity activity) {
        int overlay = themeOverlay(AppStore.get(activity).settings().markerColor);
        if (overlay != 0) activity.getTheme().applyStyle(overlay, true);
    }

    @StyleRes
    private static int themeOverlay(String colorId) {
        switch (colorId) {
            case "pink": return R.style.ThemeOverlay_PeriodTracking_Pink;
            case "purple": return R.style.ThemeOverlay_PeriodTracking_Purple;
            case "blue": return R.style.ThemeOverlay_PeriodTracking_Blue;
            case "teal": return R.style.ThemeOverlay_PeriodTracking_Teal;
            case "orange": return R.style.ThemeOverlay_PeriodTracking_Orange;
            default: return 0; // red is the base theme
        }
    }

    @StringRes
    static int colorName(String colorId) {
        switch (colorId) {
            case "pink": return R.string.color_pink;
            case "purple": return R.string.color_purple;
            case "blue": return R.string.color_blue;
            case "teal": return R.string.color_teal;
            case "orange": return R.string.color_orange;
            default: return R.string.color_red;
        }
    }

    private static int blend(int color, int bg, float amount) {
        int r = Math.round(Color.red(color) * amount + Color.red(bg) * (1 - amount));
        int g = Math.round(Color.green(color) * amount + Color.green(bg) * (1 - amount));
        int b = Math.round(Color.blue(color) * amount + Color.blue(bg) * (1 - amount));
        return Color.rgb(r, g, b);
    }

    // ----- Shapes -----

    /** Material "favorite" heart in a 24x24 box. */
    private static final String HEART_PATH = "M12,21.35l-1.45,-1.32C5.4,15.36 2,12.28 2,8.5 2,5.42 4.42,3 7.5,3"
            + "c1.74,0 3.41,0.81 4.5,2.09C13.09,3.81 14.76,3 16.5,3 19.58,3 22,5.42 22,8.5"
            + "c0,3.78 -3.4,6.86 -8.55,11.54L12,21.35z";
    private static final String DROP_PATH = "M12,2.5C12,2.5 4.5,10.6 4.5,14.75a7.5,7.5 0,0 0,15 0C19.5,10.6 12,2.5 12,2.5z";

    /**
     * The shape as a path about 20 units wide, centred on (0, 0) where the day number or
     * countdown goes. Scale it by size / 20 to draw it.
     */
    static Path shape(String shapeId) {
        Path p;
        float cx = 12f, cy = 12f;
        switch (shapeId) {
            case "circle":
                p = new Path();
                p.addCircle(12f, 12f, 10f, Path.Direction.CW);
                break;
            case "star":
                p = star(12f, 12.8f, 11.5f, 5.6f);
                cy = 13.2f;
                break;
            case "flower":
                p = new Path();
                for (int i = 0; i < 5; i++) {
                    double a = Math.toRadians(-90 + i * 72);
                    p.addCircle(12f + (float) (5.6 * Math.cos(a)), 12f + (float) (5.6 * Math.sin(a)), 4.9f, Path.Direction.CW);
                }
                p.addCircle(12f, 12f, 5.5f, Path.Direction.CW);
                break;
            case "drop":
                p = PathParser.createPathFromPathData(DROP_PATH);
                cy = 14.2f;
                break;
            default: // heart
                p = PathParser.createPathFromPathData(HEART_PATH);
                cy = 12.175f;
                break;
        }
        Matrix m = new Matrix();
        m.setTranslate(-cx, -cy);
        p.transform(m);
        return p;
    }

    private static Path star(float cx, float cy, float outer, float inner) {
        Path p = new Path();
        for (int i = 0; i < 10; i++) {
            double a = Math.toRadians(-90 + i * 36);
            float r = i % 2 == 0 ? outer : inner;
            float x = cx + (float) (r * Math.cos(a));
            float y = cy + (float) (r * Math.sin(a));
            if (i == 0) p.moveTo(x, y);
            else p.lineTo(x, y);
        }
        p.close();
        return p;
    }

    @StringRes
    static int shapeName(String shapeId) {
        switch (shapeId) {
            case "circle": return R.string.shape_circle;
            case "star": return R.string.shape_star;
            case "flower": return R.string.shape_flower;
            case "drop": return R.string.shape_drop;
            default: return R.string.shape_heart;
        }
    }

    // ----- Characters -----

    /**
     * A character that greets the user on the home page. To add one: put its picture in
     * res/drawable-nodpi, add its id to {@link Settings#CHARACTERS}, and add a case here with
     * where its mouth and head are on the picture (for feeding on the home page).
     */
    static final class Character {
        @StringRes final int name;
        /** 0 for "no character". */
        @DrawableRes final int picture;
        /** Said before the greeting, such as "Meow!"; 0 for none. */
        @StringRes final int sound;
        /** Centre of the drawn mouth, as fractions of the picture's width and height. */
        final float mouthX;
        final float mouthY;
        /** The head (where dropped food counts), as fractions: left, top, right, bottom. */
        final float[] head;
        /** Shown while asleep; 0 to keep {@link #picture}. */
        @DrawableRes final int sleeping;
        /** The same character drawn hungry (with its own mouth and head), or null. */
        @Nullable final Character hungry;

        Character(int name, int picture, int sound, float mouthX, float mouthY, float[] head) {
            this(name, picture, sound, mouthX, mouthY, head, 0, null);
        }

        Character(int name, int picture, int sound, float mouthX, float mouthY, float[] head,
                  int sleeping, @Nullable Character hungry) {
            this.name = name;
            this.picture = picture;
            this.sound = sound;
            this.mouthX = mouthX;
            this.mouthY = mouthY;
            this.head = head;
            this.sleeping = sleeping;
            this.hungry = hungry;
        }
    }

    static Character character(String id) {
        switch (id) {
            case "black_cat":
                Character crying = new Character(R.string.character_black_cat, R.drawable.character_black_cat_crying,
                        R.string.character_black_cat_sound, 0.418f, 0.537f, new float[] {0.03f, 0.02f, 0.95f, 0.62f});
                return new Character(R.string.character_black_cat, R.drawable.character_black_cat, R.string.character_black_cat_sound,
                        0.408f, 0.495f, new float[] {0.03f, 0.02f, 0.90f, 0.64f},
                        R.drawable.character_black_cat_sleeping, crying);
            default:
                return new Character(R.string.character_none, 0, 0, 0f, 0f, new float[4]);
        }
    }
}
