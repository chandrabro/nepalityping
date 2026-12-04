package com.nepalityper.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.inputmethodservice.InputMethodService;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodManager;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** System-wide Nepali keyboard: type Roman letters, get Devanagari suggestions (works offline). */
public class NepaliIME extends InputMethodService {
    private static final int BG = 0xFF1B1B1E, KEY = 0xFF3A3A3F, KEY_DOWN = 0xFF5A5A61, KEY_FN = 0xFF2A2A2E,
            TEXT = 0xFFF2F2F2, ACCENT = 0xFFE0344F, STRIP = 0xFF242428;

    private Transliterator tr;
    private final StringBuilder composing = new StringBuilder();
    private boolean nepali = true, shift = false, symbols = false, caps = false;
    private LinearLayout root, strip, keysBox;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable repeatDelete;

    private static final String[][] LETTERS = {
            {"1", "2", "3", "4", "5", "6", "7", "8", "9", "0"},
            {"q", "w", "e", "r", "t", "y", "u", "i", "o", "p"},
            {"a", "s", "d", "f", "g", "h", "j", "k", "l"},
            {"SHIFT", "z", "x", "c", "v", "b", "n", "m", "DEL"},
            {"SYM", ",", "LANG", "SPACE", ".", "ENTER"}};
    private static final String[][] SYMS = {
            {"1", "2", "3", "4", "5", "6", "7", "8", "9", "0"},
            {"@", "#", "रु", "_", "&", "-", "+", "(", ")", "/"},
            {"*", "\"", "'", ":", ";", "!", "?", "%", "=", "।"},
            {"~", "॥", "<", ">", "[", "]", "{", "}", "DEL"},
            {"ABC", ",", "LANG", "SPACE", ".", "ENTER"}};

    @Override public void onCreate() {
        super.onCreate();
        tr = new Transliterator();
        try { tr.loadWords(getAssets().open("words.txt")); } catch (Exception ignored) { }
        loadLearned();
    }

    private int dp(float v) { return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()); }
    private SharedPreferences prefs() { return getSharedPreferences("nepali", Context.MODE_PRIVATE); }

    private void loadLearned() {
        String s = prefs().getString("learned", "");
        for (String line : s.split("\n")) {
            int t = line.indexOf('\t');
            if (t > 0) tr.learn(line.substring(0, t), line.substring(t + 1));
        }
    }
    private void saveLearned() {
        StringBuilder sb = new StringBuilder();
        for (java.util.Map.Entry<String, String> e : tr.getLearned().entrySet()) sb.append(e.getKey()).append('\t').append(e.getValue()).append('\n');
        prefs().edit().putString("learned", sb.toString()).apply();
    }

    @Override public View onCreateInputView() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        hs.setBackgroundColor(STRIP);
        strip = new LinearLayout(this);
        strip.setOrientation(LinearLayout.HORIZONTAL);
        strip.setGravity(Gravity.CENTER_VERTICAL);
        strip.setPadding(dp(4), 0, dp(4), 0);
        hs.addView(strip, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(46)));
        root.addView(hs, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46)));
        keysBox = new LinearLayout(this);
        keysBox.setOrientation(LinearLayout.VERTICAL);
        keysBox.setPadding(dp(3), dp(4), dp(3), dp(6));
        root.addView(keysBox);
        buildKeys();
        updateStrip();
        return root;
    }

    @Override public void onStartInputView(EditorInfo info, boolean restarting) {
        super.onStartInputView(info, restarting);
        composing.setLength(0);
        int cls = info.inputType & InputType.TYPE_MASK_CLASS;
        symbols = cls == InputType.TYPE_CLASS_NUMBER || cls == InputType.TYPE_CLASS_PHONE;
        if (keysBox != null) { buildKeys(); updateStrip(); }
    }

    @Override public void onFinishInput() { super.onFinishInput(); composing.setLength(0); }

    @Override public void onUpdateSelection(int oldSelStart, int oldSelEnd, int newSelStart, int newSelEnd, int candStart, int candEnd) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candStart, candEnd);
        if (composing.length() > 0 && (newSelStart != candEnd || newSelEnd != candEnd)) {
            composing.setLength(0);
            InputConnection ic = getCurrentInputConnection();
            if (ic != null) ic.finishComposingText();
            updateStrip();
        }
    }

    // ---------------- keyboard UI ----------------
    private void buildKeys() {
        keysBox.removeAllViews();
        String[][] rows = symbols ? SYMS : LETTERS;
        for (int r = 0; r < rows.length; r++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            if (r == 2 && !symbols) row.setPadding(dp(16), 0, dp(16), 0);
            for (String k : rows[r]) {
                float weight = 1f;
                if (k.equals("SPACE")) weight = 4f;
                else if (k.equals("SHIFT") || k.equals("DEL")) weight = 1.5f;
                else if (k.equals("SYM") || k.equals("ABC") || k.equals("ENTER") || k.equals("LANG")) weight = 1.4f;
                row.addView(makeKey(k), new LinearLayout.LayoutParams(0, dp(r == 0 ? 42 : 50), weight));
            }
            keysBox.addView(row);
        }
    }

    private StateListDrawable keyBg(int normal) {
        StateListDrawable s = new StateListDrawable();
        GradientDrawable down = new GradientDrawable(); down.setColor(KEY_DOWN); down.setCornerRadius(dp(7));
        GradientDrawable up = new GradientDrawable(); up.setColor(normal); up.setCornerRadius(dp(7));
        s.addState(new int[]{android.R.attr.state_pressed}, down);
        s.addState(new int[]{}, up);
        return s;
    }

    private View makeKey(final String k) {
        TextView t = new TextView(this);
        t.setGravity(Gravity.CENTER);
        t.setTextColor(TEXT);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 21);
        boolean fn = k.length() > 2 || k.equals(",") || k.equals(".");
        String label = k;
        switch (k) {
            case "SHIFT": label = caps ? "⇪" : "⇧"; break;
            case "DEL": label = "⌫"; break;
            case "SYM": label = "?123"; break;
            case "ABC": label = "ABC"; break;
            case "ENTER": label = "⏎"; break;
            case "SPACE": label = nepali ? "नेपाली" : "English"; break;
            case "LANG": label = nepali ? "ने" : "EN"; break;
            case ".": label = nepali && !symbols ? "।" : "."; break;
            default:
                if (k.length() == 1 && Character.isLetter(k.charAt(0)) && k.charAt(0) < 128) label = shift ? k.toUpperCase() : k;
                else if (nepali && k.length() == 1 && Character.isDigit(k.charAt(0)) && prefs().getBoolean("nepali_digits", false)) label = Transliterator.digits(k);
        }
        t.setText(label);
        if (k.equals("SPACE")) { t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14); t.setTextColor(0xFFB8B8B8); }
        if (k.equals("SYM") || k.equals("ABC")) t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        if (k.equals("SHIFT") && shift) t.setTextColor(ACCENT);
        if (k.equals("LANG")) { t.setTextColor(nepali ? ACCENT : TEXT); t.setTypeface(Typeface.DEFAULT_BOLD); }
        t.setBackground(keyBg(fn && !k.equals("SPACE") ? KEY_FN : KEY));
        LinearLayout wrap = new LinearLayout(this);
        wrap.setPadding(dp(2.5f), dp(3), dp(2.5f), dp(3));
        wrap.addView(t, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        if (k.equals("DEL")) {
            t.setOnTouchListener((v, e) -> {
                if (e.getAction() == MotionEvent.ACTION_DOWN) {
                    v.setPressed(true); v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                    onDelete();
                    repeatDelete = new Runnable() { public void run() { onDelete(); handler.postDelayed(this, 60); } };
                    handler.postDelayed(repeatDelete, 400);
                } else if (e.getAction() == MotionEvent.ACTION_UP || e.getAction() == MotionEvent.ACTION_CANCEL) {
                    v.setPressed(false); handler.removeCallbacks(repeatDelete);
                }
                return true;
            });
        } else {
            t.setOnClickListener(v -> { v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); onKey(k); });
            if (k.equals("LANG") || k.equals("SPACE")) {
                t.setOnLongClickListener(v -> {
                    InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
                    if (imm != null) imm.showInputMethodPicker();
                    return true;
                });
            }
            if (k.equals("SHIFT")) t.setOnLongClickListener(v -> { caps = true; shift = true; buildKeys(); return true; });
        }
        return wrap;
    }

    // ---------------- suggestions ----------------
    private void updateStrip() {
        if (strip == null) return;
        strip.removeAllViews();
        if (composing.length() == 0) {
            TextView h = new TextView(this);
            h.setText(nepali ? "  Roman मा टाइप गर्नुहोस् · space = पहिलो शब्द" : "  English");
            h.setTextColor(0xFF8C8C92); h.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            strip.addView(h);
            return;
        }
        final String roman = composing.toString();
        addChip(roman, 0xFF9A9AA0, false, v -> commitWord(roman, false));
        List<String> list = tr.suggest(roman, 7);
        for (int i = 0; i < list.size(); i++) {
            final String w = list.get(i);
            addChip(w, i == 0 ? ACCENT : TEXT, i == 0, v -> {
                tr.learn(roman, w); saveLearned();
                commitText(w + " ");
            });
        }
    }

    private void addChip(String text, int color, boolean bold, View.OnClickListener l) {
        TextView c = new TextView(this);
        c.setText(text); c.setTextColor(color);
        c.setTextSize(TypedValue.COMPLEX_UNIT_SP, text.matches("[\\x00-\\x7F]+") ? 14 : 20);
        if (bold) c.setTypeface(Typeface.DEFAULT_BOLD);
        c.setPadding(dp(14), 0, dp(14), 0);
        c.setGravity(Gravity.CENTER);
        c.setBackground(keyBg(STRIP));
        c.setOnClickListener(l);
        strip.addView(c, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    // ---------------- input handling ----------------
    private void commitText(String s) {
        InputConnection ic = getCurrentInputConnection();
        composing.setLength(0);
        if (ic != null) ic.commitText(s, 1);
        updateStrip();
    }

    /** Commit current roman word as Nepali (best guess) or as typed. */
    private void commitWord(String suffix, boolean convert) {
        String out;
        if (convert) out = tr.best(composing.toString()) + suffix;
        else out = suffix.equals(composing.toString()) ? suffix + " " : composing + suffix;
        commitText(out);
    }

    private void flushComposing() {
        if (composing.length() > 0) commitText(tr.best(composing.toString()));
    }

    private void onKey(String k) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        switch (k) {
            case "SHIFT": shift = !shift; caps = false; buildKeys(); return;
            case "SYM": symbols = true; buildKeys(); return;
            case "ABC": symbols = false; buildKeys(); return;
            case "LANG": flushComposing(); nepali = !nepali; buildKeys(); updateStrip(); return;
            case "SPACE":
                if (composing.length() > 0) commitWord(" ", true); else ic.commitText(" ", 1);
                return;
            case "ENTER":
                flushComposing();
                EditorInfo ei = getCurrentInputEditorInfo();
                int action = ei == null ? EditorInfo.IME_ACTION_NONE : ei.imeOptions & EditorInfo.IME_MASK_ACTION;
                boolean noEnterAction = ei != null && (ei.imeOptions & EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0;
                if (!noEnterAction && action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED) ic.performEditorAction(action);
                else { ic.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER)); ic.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER)); }
                return;
        }
        if (k.length() == 1 && Character.isLetter(k.charAt(0)) && k.charAt(0) < 128 || (nepali && k.equals("~"))) {
            String ch = shift ? k.toUpperCase() : k;
            if (shift && !caps) { shift = false; buildKeys(); }
            if (!nepali) { ic.commitText(ch, 1); return; }
            composing.append(ch);
            ic.setComposingText(composing, 1);
            updateStrip();
            return;
        }
        // punctuation / digits / symbols: finish the current word first
        String out = k;
        if (nepali && k.equals(".") && !symbols) out = "।";
        if (nepali && k.length() == 1 && Character.isDigit(k.charAt(0)) && prefs().getBoolean("nepali_digits", false)) out = Transliterator.digits(k);
        if (composing.length() > 0) commitWord(out, true); else ic.commitText(out, 1);
    }

    private void onDelete() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        if (composing.length() > 0) {
            composing.setLength(composing.length() - 1);
            if (composing.length() == 0) ic.commitText("", 1); else ic.setComposingText(composing, 1);
            updateStrip();
            return;
        }
        CharSequence sel = ic.getSelectedText(0);
        if (sel != null && sel.length() > 0) ic.commitText("", 1);
        else { ic.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL)); ic.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DEL)); }
    }
}
