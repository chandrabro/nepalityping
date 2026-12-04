package com.nepalityper.app;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Setup screen + a notepad that converts Roman typing to Nepali (works with any keyboard). */
public class MainActivity extends Activity {
    private static final int RED = 0xFFC8102E, INK = 0xFF1D1B1A, MUTE = 0xFF8A8580, LINE = 0xFFE6E1DB, BG = 0xFFF7F5F2;
    private Transliterator tr;
    private EditText editor;
    private LinearLayout strip;
    private TextView status;
    private boolean busy = false;
    private static final Pattern WORD_END = Pattern.compile("[A-Za-z~]+$");

    private int dp(float v) { return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()); }
    private SharedPreferences prefs() { return getSharedPreferences("nepali", Context.MODE_PRIVATE); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        tr = new Transliterator();
        try { tr.loadWords(getAssets().open("words.txt")); } catch (Exception ignored) { }

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BG);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(16), dp(20), dp(16), dp(20));
        scroll.addView(col);

        TextView title = new TextView(this);
        title.setText("अ  नेपाली टाइपर");
        title.setTextSize(24); title.setTypeface(Typeface.DEFAULT_BOLD); title.setTextColor(RED);
        col.addView(title);
        TextView sub = new TextView(this);
        sub.setText("Type Nepali with English letters – fully offline. mero ghar → मेरो घर");
        sub.setTextColor(MUTE); sub.setTextSize(14); sub.setPadding(0, dp(4), 0, dp(14));
        col.addView(sub);

        // --- keyboard setup card ---
        LinearLayout card = card();
        status = new TextView(this);
        status.setTextSize(15); status.setTextColor(INK);
        card.addView(status);
        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setPadding(0, dp(10), 0, 0);
        btnRow.addView(button("1. Enable keyboard", true, v -> startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))), weight());
        btnRow.addView(space());
        btnRow.addView(button("2. Choose keyboard", false, v -> {
            InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null) imm.showInputMethodPicker();
        }), weight());
        card.addView(btnRow);
        TextView tip = new TextView(this);
        tip.setText("After enabling, the Nepali keyboard works in WhatsApp, Messenger, Facebook, Gmail – everywhere. Long-press ने or space to switch keyboards.");
        tip.setTextColor(MUTE); tip.setTextSize(13); tip.setPadding(0, dp(10), 0, 0);
        card.addView(tip);
        col.addView(card);

        // --- notepad ---
        LinearLayout pad = card();
        editor = new EditText(this);
        editor.setHint("यहाँ टाइप गर्नुहोस्… (mero ghar butwal ho.)");
        editor.setTextSize(20); editor.setMinLines(6); editor.setGravity(Gravity.TOP);
        editor.setBackgroundColor(Color.TRANSPARENT);
        editor.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        editor.setText(prefs().getString("note", ""));
        pad.addView(editor);
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        strip = new LinearLayout(this);
        strip.setGravity(Gravity.CENTER_VERTICAL);
        hs.addView(strip);
        pad.addView(hs, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)));
        col.addView(pad);

        final CheckBox digits = new CheckBox(this);
        digits.setText("Nepali digits (१२३) on the keyboard");
        digits.setTextColor(INK);
        digits.setChecked(prefs().getBoolean("nepali_digits", false));
        digits.setOnCheckedChangeListener((v, on) -> prefs().edit().putBoolean("nepali_digits", on).apply());
        col.addView(digits);

        LinearLayout actions = new LinearLayout(this);
        actions.setPadding(0, dp(8), 0, 0);
        actions.addView(button("Copy", true, v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("nepali", editor.getText().toString()));
            Toast.makeText(this, "Copied ✓", Toast.LENGTH_SHORT).show();
        }), weight());
        actions.addView(space());
        actions.addView(button("Share", false, v -> {
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("text/plain");
            i.putExtra(Intent.EXTRA_TEXT, editor.getText().toString());
            startActivity(Intent.createChooser(i, "Share"));
        }), weight());
        actions.addView(space());
        actions.addView(button("Clear", false, v -> editor.setText("")), weight());
        col.addView(actions);
        setContentView(scroll);

        editor.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int c, int d) { }
            public void onTextChanged(CharSequence s, int a, int c, int d) { }
            public void afterTextChanged(Editable s) { onEdit(s); }
        });
        renderStrip();
    }

    @Override protected void onResume() {
        super.onResume();
        status.setText(isEnabled() ? "✓ Nepali keyboard is enabled" : "Set up the Nepali keyboard (2 steps):");
    }

    @Override protected void onPause() {
        super.onPause();
        prefs().edit().putString("note", editor.getText().toString()).apply();
    }

    private boolean isEnabled() {
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm == null) return false;
        for (InputMethodInfo i : imm.getEnabledInputMethodList()) if (i.getPackageName().equals(getPackageName())) return true;
        return false;
    }

    /** When typing with another keyboard: convert the Roman word just before a space/punctuation. */
    private void onEdit(Editable s) {
        if (busy) return;
        int pos = editor.getSelectionStart();
        if (pos > 1) {
            char last = s.charAt(pos - 1);
            if (" .,?!;:\n".indexOf(last) >= 0) {
                Matcher m = WORD_END.matcher(s.subSequence(0, pos - 1));
                String delim = last == '.' ? "।" : String.valueOf(last);
                busy = true;
                if (m.find()) s.replace(m.start(), pos, tr.best(m.group()) + delim);
                else if (last == '.' && pos > 1 && s.charAt(pos - 2) > 0x900) s.replace(pos - 1, pos, "।");
                busy = false;
            }
        }
        renderStrip();
    }

    private void renderStrip() {
        strip.removeAllViews();
        int pos = editor.getSelectionStart();
        if (pos < 0) return;
        Matcher m = WORD_END.matcher(editor.getText().subSequence(0, pos));
        if (!m.find()) {
            TextView h = new TextView(this);
            h.setText("Suggestions appear here while you type in Roman letters");
            h.setTextColor(MUTE); h.setTextSize(13);
            strip.addView(h);
            return;
        }
        final int start = m.start();
        final String roman = m.group();
        List<String> list = tr.suggest(roman, 7);
        for (int i = 0; i < list.size(); i++) {
            final String w = list.get(i);
            TextView c = new TextView(this);
            c.setText(w); c.setTextSize(19);
            c.setTextColor(i == 0 ? RED : INK);
            if (i == 0) c.setTypeface(Typeface.DEFAULT_BOLD);
            c.setPadding(dp(12), dp(6), dp(12), dp(6));
            c.setOnClickListener(v -> {
                tr.learn(roman, w);
                busy = true;
                editor.getText().replace(start, start + roman.length(), w + " ");
                busy = false;
                renderStrip();
            });
            strip.addView(c);
        }
    }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(14), dp(14), dp(14), dp(14));
        GradientDrawable g = new GradientDrawable();
        g.setColor(Color.WHITE); g.setCornerRadius(dp(14)); g.setStroke(dp(1), LINE);
        c.setBackground(g);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(12);
        c.setLayoutParams(lp);
        return c;
    }

    private Button button(String text, boolean primary, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text); b.setAllCaps(false); b.setTextSize(14);
        b.setTextColor(primary ? Color.WHITE : INK);
        GradientDrawable g = new GradientDrawable();
        g.setColor(primary ? RED : Color.WHITE); g.setCornerRadius(dp(10)); g.setStroke(dp(1), primary ? RED : LINE);
        b.setBackground(g);
        b.setOnClickListener(l);
        return b;
    }
    private LinearLayout.LayoutParams weight() { return new LinearLayout.LayoutParams(0, dp(46), 1f); }
    private View space() { View v = new View(this); v.setLayoutParams(new LinearLayout.LayoutParams(dp(8), 1)); return v; }
}
