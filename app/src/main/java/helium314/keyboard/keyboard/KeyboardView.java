/*
 * Copyright (C) 2010 The Android Open Source Project
 * modified
 * SPDX-License-Identifier: Apache-2.0 AND GPL-3.0-only
 */

package helium314.keyboard.keyboard;

import static helium314.keyboard.keyboard.KeyboardTheme.STYLE_ROUNDED;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.TypedArray;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Paint.Align;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.NinePatchDrawable;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.Interpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import helium314.keyboard.keyboard.emoji.EmojiPageKeyboardView;
import helium314.keyboard.keyboard.internal.KeyDrawParams;
import helium314.keyboard.keyboard.internal.KeyVisualAttributes;
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode;
import helium314.keyboard.latin.R;
import helium314.keyboard.latin.common.ColorType;
import helium314.keyboard.latin.common.Colors;
import helium314.keyboard.latin.common.Constants;
import helium314.keyboard.latin.ios.IosActionKeyState;
import helium314.keyboard.latin.ios.IosTrackpad;
import helium314.keyboard.latin.common.StringUtilsKt;
import helium314.keyboard.latin.settings.Defaults;
import helium314.keyboard.latin.settings.Settings;
import helium314.keyboard.latin.settings.SettingsKt;
import helium314.keyboard.latin.suggestions.MoreSuggestions;
import helium314.keyboard.latin.suggestions.MoreSuggestionsView;
import helium314.keyboard.latin.utils.ColorUtilKt;
import helium314.keyboard.latin.utils.KtxKt;
import helium314.keyboard.latin.utils.TypefaceUtils;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;

/** A view that renders a virtual {@link Keyboard}. */
// todo: this ThemeStyle-dependent stuff really should not be in here!
public class KeyboardView extends View {
    // XML attributes
    private final KeyVisualAttributes mKeyVisualAttributes;
    // Default keyLabelFlags from {@link KeyboardTheme}.
    // Currently only "alignHintLabelToBottom" is supported.
    private final int mDefaultKeyLabelFlags;
    private final float mKeyHintLetterPadding;
    private final String mKeyPopupHintLetter;
    private final float mKeyPopupHintLetterPadding;
    private final float mKeyShiftedLetterHintPadding;
    private final float mKeyTextShadowRadius;
    private final float mVerticalCorrection;
    private final Drawable mKeyBackground;
    private final Drawable mFunctionalKeyBackground;
    private final Drawable mActionKeyBackground;
    private final Drawable mSpacebarBackground;
    private final float mSpacebarIconWidthRatio;
    private final Rect mKeyBackgroundPadding = new Rect();
    private static final float KET_TEXT_SHADOW_RADIUS_DISABLED = -1.0f;
    private final Colors mColors;
    private float mKeyScaleForText;
    protected float mFontSizeMultiplier;
    // iOS emoji grid: one fixed glyph size for every cell
    private float mLabelTextSizeOverride;
    protected float mHintFontSizeMultiplier;

    // The maximum key label width in the proportion to the key width.
    private static final float MAX_LABEL_RATIO = 0.90f;

    // Main keyboard
    // TODO: Consider having a dummy keyboard object to make this @NonNull
    @Nullable
    private Keyboard mKeyboard;
    @NonNull
    private final KeyDrawParams mKeyDrawParams = new KeyDrawParams();

    // Drawing
    /** True if all keys should be drawn */
    private boolean mInvalidateAllKeys;
    /** The keys that should be drawn */
    private final HashSet<Key> mInvalidatedKeys = new HashSet<>();
    /** The working rectangle for clipping */
    private final Rect mClipRect = new Rect();
    /** The keyboard bitmap buffer for faster updates */
    private Bitmap mOffscreenBuffer;
    /** Flag for whether the key hints should be displayed */
    private boolean mShowsHints;
    /** Scale for downscaling icons and fixed size backgrounds if keyboard height is set below 80% */
    private float mIconScaleFactor;
    /** The canvas for the above mutable keyboard bitmap */
    @NonNull
    private final Canvas mOffscreenCanvas = new Canvas();
    @NonNull
    private final Paint mPaint = new Paint();
    private final Paint.FontMetrics mFontMetrics = new Paint.FontMetrics();

    // NovaType liquid glass keys (iOS style only)
    private static final int NOVA_NEON = 0xFF3CFF6B;
    private static final int NOVA_NEON_TOP = 0xFF5CFF8C;
    private static final int NOVA_NEON_BOTTOM = 0xFF1FD45C;
    private static final int NOVA_NEON_INK = 0xFF052E17;
    private final Paint mGlassPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mGlassBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF mGlassRect = new RectF();
    private final Path mGlassClipPath = new Path();
    private final Map<Key, Float> mGlassPressProgress = new HashMap<>();
    private float mGlassOpacity;
    private float mKeyTransparency;
    private float mKeyRoundness;
    private float mNeonGlow;
    private float mAnimationSpeed;
    private boolean mPressAnimation;
    private boolean mGlassRipple;
    private boolean mReflections;
    private boolean mReducedMotion;
    private boolean mNovaGlass;
    private float mDensity;
    private ValueAnimator mGlassPressAnimator;
    @Nullable
    private Key mGlassAnimatedKey;

    public KeyboardView(final Context context, final AttributeSet attrs) {
        this(context, attrs, R.attr.keyboardViewStyle);
    }

    public KeyboardView(final Context context, final AttributeSet attrs, final int defStyle) {
        super(context, attrs, defStyle);
        mColors = Settings.getValues().mColors;

        final TypedArray keyboardViewAttr = context.obtainStyledAttributes(attrs,
                R.styleable.KeyboardView, defStyle, R.style.KeyboardView);
        if (this instanceof MoreSuggestionsView)
            mKeyBackground = mColors.selectAndColorDrawable(keyboardViewAttr, ColorType.MORE_SUGGESTIONS_WORD_BACKGROUND);
        else if (this instanceof PopupKeysKeyboardView)
            mKeyBackground = mColors.selectAndColorDrawable(keyboardViewAttr, ColorType.POPUP_KEYS_BACKGROUND);
        else
            mKeyBackground = mColors.selectAndColorDrawable(keyboardViewAttr, ColorType.KEY_BACKGROUND);
        mKeyBackground.getPadding(mKeyBackgroundPadding);
        mFunctionalKeyBackground = mColors.selectAndColorDrawable(keyboardViewAttr, ColorType.FUNCTIONAL_KEY_BACKGROUND);
        mSpacebarBackground = mColors.selectAndColorDrawable(keyboardViewAttr, ColorType.SPACE_BAR_BACKGROUND);
        if (this instanceof PopupKeysKeyboardView)
            mActionKeyBackground = mColors.selectAndColorDrawable(keyboardViewAttr, ColorType.ACTION_KEY_POPUP_KEYS_BACKGROUND);
        else
            mActionKeyBackground = mColors.selectAndColorDrawable(keyboardViewAttr, ColorType.ACTION_KEY_BACKGROUND);

        mSpacebarIconWidthRatio = keyboardViewAttr.getFloat(
                R.styleable.KeyboardView_spacebarIconWidthRatio, 1.0f);
        mKeyHintLetterPadding = keyboardViewAttr.getDimension(
                R.styleable.KeyboardView_keyHintLetterPadding, 0.0f);
        mKeyPopupHintLetter = Settings.getValues().mShowsPopupHints
                ? keyboardViewAttr.getString(R.styleable.KeyboardView_keyPopupHintLetter)
                : "";
        mKeyPopupHintLetterPadding = keyboardViewAttr.getDimension(
                R.styleable.KeyboardView_keyPopupHintLetterPadding, 0.0f);
        mKeyShiftedLetterHintPadding = keyboardViewAttr.getDimension(
                R.styleable.KeyboardView_keyShiftedLetterHintPadding, 0.0f);
        mKeyTextShadowRadius = keyboardViewAttr.getFloat(
                R.styleable.KeyboardView_keyTextShadowRadius, KET_TEXT_SHADOW_RADIUS_DISABLED);
        mVerticalCorrection = keyboardViewAttr.getDimension(
                R.styleable.KeyboardView_verticalCorrection, 0.0f);
        keyboardViewAttr.recycle();

        final TypedArray keyAttr = context.obtainStyledAttributes(attrs,
                R.styleable.Keyboard_Key, defStyle, R.style.KeyboardView);
        mDefaultKeyLabelFlags = keyAttr.getInt(R.styleable.Keyboard_Key_keyLabelFlags, 0);
        mKeyVisualAttributes = KeyVisualAttributes.newInstance(keyAttr);
        keyAttr.recycle();

        mPaint.setAntiAlias(true);
        mDensity = getResources().getDisplayMetrics().density;
        readNovaGlassPreferences();
    }

    /** Reads the NovaType glass settings once per keyboard load; all values are clamped defensively. */
    private void readNovaGlassPreferences() {
        final SharedPreferences prefs = KtxKt.prefs(getContext());
        mNovaGlass = this instanceof MainKeyboardView
                && KeyboardTheme.STYLE_IOS.equals(mColors.getThemeStyle());
        mGlassOpacity = clamp(prefs.getFloat(Settings.PREF_NOVA_GLASS_OPACITY,
                Defaults.PREF_NOVA_GLASS_OPACITY), 0f, 1f);
        mKeyTransparency = clamp(prefs.getFloat(Settings.PREF_NOVA_KEY_TRANSPARENCY,
                Defaults.PREF_NOVA_KEY_TRANSPARENCY), 0f, 1f);
        mKeyRoundness = clamp(prefs.getFloat(Settings.PREF_NOVA_KEY_ROUNDNESS,
                Defaults.PREF_NOVA_KEY_ROUNDNESS), 0f, 1f);
        mNeonGlow = clamp(prefs.getFloat(Settings.PREF_NOVA_NEON_GLOW,
                Defaults.PREF_NOVA_NEON_GLOW), 0f, 1f);
        mAnimationSpeed = clamp(prefs.getFloat(Settings.PREF_NOVA_ANIMATION_SPEED,
                Defaults.PREF_NOVA_ANIMATION_SPEED), 0.25f, 2.5f);
        mPressAnimation = prefs.getBoolean(Settings.PREF_NOVA_PRESS_ANIMATION,
                Defaults.PREF_NOVA_PRESS_ANIMATION);
        mGlassRipple = prefs.getBoolean(Settings.PREF_NOVA_GLASS_RIPPLE,
                Defaults.PREF_NOVA_GLASS_RIPPLE);
        mReflections = prefs.getBoolean(Settings.PREF_NOVA_REFLECTIONS,
                Defaults.PREF_NOVA_REFLECTIONS);
        // Honour both the NovaType switch and the system animator duration scale.
        mReducedMotion = SettingsKt.isReducedMotion(getContext());
    }

    private static float clamp(final float value, final float min, final float max) {
        return Math.max(min, Math.min(max, value));
    }

    @Nullable
    public KeyVisualAttributes getKeyVisualAttribute() {
        return mKeyVisualAttributes;
    }

    private static void blendAlpha(@NonNull final Paint paint, final int alpha) {
        final int color = paint.getColor();
        paint.setARGB((paint.getAlpha() * alpha) / Constants.Color.ALPHA_OPAQUE,
                Color.red(color), Color.green(color), Color.blue(color));
    }

    public void setHardwareAcceleratedDrawingEnabled(final boolean enabled) {
        if (!enabled) return;
        setLayerType(LAYER_TYPE_HARDWARE, null);
    }

    /**
     * Attaches a keyboard to this view. The keyboard can be switched at any time and the
     * view will re-layout itself to accommodate the keyboard.
     * @see Keyboard
     * @see #getKeyboard()
     * @param keyboard the keyboard to display in this view
     */
    public void setKeyboard(@NonNull final Keyboard keyboard) {
        if (keyboard instanceof MoreSuggestions) {
            mColors.setBackground(this, ColorType.MORE_SUGGESTIONS_BACKGROUND);
        } else if (keyboard instanceof PopupKeysKeyboard) {
            mColors.setBackground(this, ColorType.POPUP_KEYS_BACKGROUND);
        } else {
            // actual background color/drawable is applied to main_keyboard_frame
            setBackgroundColor(Color.TRANSPARENT);
        }

        mKeyboard = keyboard;
        mKeyScaleForText = (float) Math.sqrt(1 / Settings.getValues().mKeyboardHeightScale);
        int scale = Math.min(2 * keyboard.mMostCommonKeyWidth, keyboard.mMostCommonKeyHeight - keyboard.mVerticalGap);
        int scaledKeySize = (int) (scale * mKeyScaleForText);
        mKeyDrawParams.updateParams(scaledKeySize, mKeyVisualAttributes);
        mKeyDrawParams.updateParams(scaledKeySize, keyboard.mKeyVisualAttributes);
        invalidateAllKeys();
        requestLayout();
        mFontSizeMultiplier = mKeyboard.mId.getElement().isEmojiLayout()
                // In the case of EmojiKeyFit, the size of emojis is taken care of by the size of the keys
                ? (Settings.getValues().mEmojiKeyFit ? 1 : Settings.getValues().mFontSizeMultiplierEmoji)
                : Settings.getValues().mFontSizeMultiplier;
        mHintFontSizeMultiplier = Settings.getValues().mHintFontSizeMultiplier;
        readNovaGlassPreferences();
        mGlassPressProgress.clear();
        if (mGlassPressAnimator != null) {
            mGlassPressAnimator.cancel();
            mGlassPressAnimator = null;
            mGlassAnimatedKey = null;
        }
    }

    /**
     * Returns the current keyboard being displayed by this view.
     * @return the currently attached keyboard
     * @see #setKeyboard(Keyboard)
     */
    @Nullable
    public Keyboard getKeyboard() {
        return mKeyboard;
    }

    protected float getVerticalCorrection() {
        return mVerticalCorrection;
    }

    @NonNull
    protected KeyDrawParams getKeyDrawParams() {
        return mKeyDrawParams;
    }

    protected void updateKeyDrawParams(final int keyHeight) {
        mKeyDrawParams.updateParams(keyHeight, mKeyVisualAttributes);
    }

    @Override
    protected void onMeasure(final int widthMeasureSpec, final int heightMeasureSpec) {
        final Keyboard keyboard = getKeyboard();
        if (keyboard == null) {
            super.onMeasure(widthMeasureSpec, heightMeasureSpec);
            return;
        }
        // The main keyboard expands to the entire this {@link KeyboardView}.
        final int width = keyboard.mOccupiedWidth + getPaddingLeft() + getPaddingRight();
        final int height = keyboard.mOccupiedHeight + getPaddingTop() + getPaddingBottom();
        setMeasuredDimension(width, height);
    }

    @Override
    protected void onDraw(@NonNull final Canvas canvas) {
        super.onDraw(canvas);
        if (canvas.isHardwareAccelerated()) {
            onDrawKeyboard(canvas);
            return;
        }

        final boolean bufferNeedsUpdates = mInvalidateAllKeys || !mInvalidatedKeys.isEmpty();
        if (bufferNeedsUpdates || mOffscreenBuffer == null) {
            if (maybeAllocateOffscreenBuffer()) {
                mInvalidateAllKeys = true;
                // TODO: Stop using the offscreen canvas even when in software rendering
                mOffscreenCanvas.setBitmap(mOffscreenBuffer);
            }
            onDrawKeyboard(mOffscreenCanvas);
        }
        canvas.drawBitmap(mOffscreenBuffer, 0.0f, 0.0f, null);
    }

    private boolean maybeAllocateOffscreenBuffer() {
        final int width = getWidth();
        final int height = getHeight();
        if (width == 0 || height == 0) {
            return false;
        }
        if (mOffscreenBuffer != null && mOffscreenBuffer.getWidth() == width
                && mOffscreenBuffer.getHeight() == height) {
            return false;
        }
        freeOffscreenBuffer();
        mOffscreenBuffer = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        return true;
    }

    private void freeOffscreenBuffer() {
        mOffscreenCanvas.setBitmap(null);
        mOffscreenCanvas.setMatrix(null);
        if (mOffscreenBuffer != null) {
            mOffscreenBuffer.recycle();
            mOffscreenBuffer = null;
        }
    }

    private void onDrawKeyboard(@NonNull final Canvas canvas) {
        final Keyboard keyboard = getKeyboard();
        if (keyboard == null) {
            return;
        }

        mShowsHints = Settings.getValues().mShowsHints;
        final float scale = Settings.getValues().mKeyboardHeightScale;
        mIconScaleFactor = scale < 0.8f ? scale + 0.2f : 1f;
        final Paint paint = mPaint;
        final Drawable background = getBackground();
        // Calculate clip region and set.
        final boolean drawAllKeys = mInvalidateAllKeys || mInvalidatedKeys.isEmpty();
        final boolean isHardwareAccelerated = canvas.isHardwareAccelerated();
        // TODO: Confirm if it's really required to draw all keys when hardware acceleration is on.
        if (drawAllKeys || isHardwareAccelerated) {
            if (!isHardwareAccelerated && background != null) {
                // Need to draw keyboard background on {@link #mOffscreenBuffer}.
                canvas.drawColor(Color.BLACK, PorterDuff.Mode.CLEAR);
                background.draw(canvas);
            }
            // Draw all keys.
            for (final Key key : keyboard.getSortedKeys()) {
                onDrawKey(key, canvas, paint);
            }
        } else {
            for (final Key key : mInvalidatedKeys) {
                if (!keyboard.hasKey(key)) {
                    continue;
                }
                if (background != null) {
                    // Need to redraw key's background on {@link #mOffscreenBuffer}.
                    final int x = key.getX() + getPaddingLeft();
                    final int y = key.getY() + getPaddingTop();
                    mClipRect.set(x, y, x + key.getWidth(), y + key.getHeight());
                    canvas.save();
                    canvas.clipRect(mClipRect);
                    canvas.drawColor(Color.BLACK, PorterDuff.Mode.CLEAR);
                    background.draw(canvas);
                    canvas.restore();
                }
                onDrawKey(key, canvas, paint);
            }
        }

        mInvalidatedKeys.clear();
        mInvalidateAllKeys = false;
    }

    private void onDrawKey(@NonNull final Key key, @NonNull final Canvas canvas,
            @NonNull final Paint paint) {
        final int keyDrawX = key.getDrawX() + getPaddingLeft();
        final int keyDrawY = key.getY() + getPaddingTop();
        canvas.translate(keyDrawX, keyDrawY);

        final KeyVisualAttributes attr = key.getVisualAttributes();
        // don't use the raw key height, linear font scaling with height is too extreme
        final KeyDrawParams params = mKeyDrawParams.mayCloneAndUpdateParams((int) (key.getHeight() * mKeyScaleForText), attr);
        params.mAnimAlpha = Constants.Color.ALPHA_OPAQUE;

        final float glassPress = mNovaGlass ? glassPressAmount(key) : 0f;
        final boolean scalePress = mNovaGlass && mPressAnimation && !mReducedMotion
                && glassPress > 0f && !key.isSpacer();
        if (scalePress) {
            final float scale = 1f - 0.022f * glassPress;
            canvas.save();
            canvas.scale(scale, scale, key.getDrawWidth() * 0.5f, key.getHeight() * 0.5f);
        }

        if (!key.isSpacer()) {
            if (mNovaGlass) {
                onDrawNovaGlassKeyBackground(key, canvas, glassPress);
            } else {
                final Drawable background = isIdleIosActionKey(key) ? mFunctionalKeyBackground
                        : key.selectBackgroundDrawable(mKeyBackground, mFunctionalKeyBackground, mSpacebarBackground, mActionKeyBackground);
                onDrawKeyBackground(key, canvas, background);
            }
        }
        // iOS trackpad: the keys stay, their labels and icons disappear
        if (!(IosTrackpad.hidesKeyLabels() && this instanceof MainKeyboardView))
            onDrawKeyTopVisuals(key, canvas, paint, params);

        if (scalePress) canvas.restore();
        canvas.translate(-keyDrawX, -keyDrawY);
    }

    /** @return 0 when idle, 1 when fully pressed; animated values in between */
    private float glassPressAmount(@NonNull final Key key) {
        final Float progress = mGlassPressProgress.get(key);
        if (progress != null) return progress;
        return key.isPressed() ? 1f : 0f;
    }

    private static int novaAlpha(final float alpha, final int color) {
        final int a = Math.max(0, Math.min(255, Math.round(alpha * 255f)));
        return (a << 24) | (color & 0x00FFFFFF);
    }

    /**
     * NovaType Liquid Glass key: translucent gradient fill, hairline rim, top reflection and
     * an optional radial press ripple. Action keys (Enter, send, ...) use the neon accent.
     */
    private void onDrawNovaGlassKeyBackground(@NonNull final Key key, @NonNull final Canvas canvas,
            final float pressAmount) {
        final int width = key.getDrawWidth();
        final int height = key.getHeight();
        if (width <= 0 || height <= 0) return;

        final boolean dark = ColorUtilKt.isDarkColor(mColors.get(ColorType.MAIN_BACKGROUND));
        final boolean action = key.hasActionKeyBackground() && !isIdleIosActionKey(key);
        final boolean functional = key.hasFunctionalBackground();
        final boolean spacebar = key.getBackgroundType() == Key.BACKGROUND_TYPE_SPACEBAR;
        final float radius = Math.min(width, height) * (0.10f + 0.26f * mKeyRoundness);
        mGlassRect.set(0f, 0f, width, height);

        // neon halo behind the key (drawn as a few cheap strokes, no blur filter per frame)
        if (action && mNeonGlow > 0f) {
            final float spread = mDensity * (1.5f + 4.5f * mNeonGlow);
            mGlassBorderPaint.setStyle(Paint.Style.STROKE);
            for (int i = 3; i >= 1; i--) {
                final float grow = spread * i / 3f;
                mGlassBorderPaint.setStrokeWidth(mDensity * 1.4f);
                mGlassBorderPaint.setColor(novaAlpha(0.035f + 0.012f * i, NOVA_NEON));
                canvas.drawRoundRect(-grow, -grow, width + grow, height + grow,
                        radius + grow, radius + grow, mGlassBorderPaint);
            }
        }

        final int topColor;
        final int bottomColor;
        if (action) {
            topColor = novaAlpha(0.94f, pressAmount > 0.01f ? 0xFF6BFF97 : NOVA_NEON_TOP);
            bottomColor = novaAlpha(0.98f, pressAmount > 0.01f ? 0xFF2AE86A : NOVA_NEON_BOTTOM);
        } else {
            final float opacityFactor = 0.65f + 0.35f * mGlassOpacity;
            float baseAlpha = dark
                    ? 0.07f + 0.20f * mKeyTransparency
                    : 0.15f + 0.55f * mKeyTransparency;
            if (functional) baseAlpha *= 0.82f;
            if (spacebar) baseAlpha *= 1.12f;
            baseAlpha = Math.max(0.02f, baseAlpha * opacityFactor + pressAmount * (dark ? 0.09f : 0.12f));
            topColor = novaAlpha(baseAlpha, dark ? 0xFFFFFF : 0xFFFFFF);
            bottomColor = novaAlpha(baseAlpha * 0.52f, 0xFFFFFF);
        }

        mGlassPaint.setStyle(Paint.Style.FILL);
        mGlassPaint.setShader(new LinearGradient(0f, 0f, 0f, height,
                topColor, bottomColor, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(mGlassRect, radius, radius, mGlassPaint);
        mGlassPaint.setShader(null);

        // clip to the key so reflections and the ripple never bleed into neighbouring keys
        mGlassClipPath.reset();
        mGlassClipPath.addRoundRect(mGlassRect, radius, radius, android.graphics.Path.Direction.CW);
        canvas.save();
        canvas.clipPath(mGlassClipPath);

        if (mReflections) {
            // broad top-light reflection, like light hitting a glass tile
            final float reflectionHeight = height * 0.62f;
            mGlassPaint.setShader(new LinearGradient(0f, 0f, 0f, reflectionHeight,
                    novaAlpha(dark ? 0.16f : 0.30f, 0xFFFFFF),
                    novaAlpha(0f, 0xFFFFFF), Shader.TileMode.CLAMP));
            canvas.drawRect(0f, 0f, width, reflectionHeight, mGlassPaint);

            // small specular spot in the upper-left corner
            mGlassPaint.setShader(new RadialGradient(
                    width * 0.28f, height * 0.06f, Math.max(width, height) * 0.72f,
                    novaAlpha(dark ? 0.10f : 0.18f, 0xFFFFFF),
                    novaAlpha(0f, 0xFFFFFF), Shader.TileMode.CLAMP));
            canvas.drawRect(0f, 0f, width, height * 0.75f, mGlassPaint);

            // diagonal refraction glint sweeping across the tile
            final int glintColor = dark ? 0x12FFFFFF : 0x22FFFFFF;
            mGlassPaint.setShader(new LinearGradient(
                    width * 0.05f, 0f, width * 0.85f, height,
                    new int[] { novaAlpha(0f, 0xFFFFFF), glintColor, novaAlpha(0f, 0xFFFFFF) },
                    new float[] { 0f, 0.42f, 1f }, Shader.TileMode.CLAMP));
            canvas.drawRect(0f, 0f, width, height, mGlassPaint);
            mGlassPaint.setShader(null);
        }

        // inner bottom shade gives the tile thickness
        mGlassPaint.setShader(new LinearGradient(0f, height * 0.55f, 0f, height,
                novaAlpha(0f, 0x000000), novaAlpha(dark ? 0.10f : 0.05f, 0x000000),
                Shader.TileMode.CLAMP));
        canvas.drawRect(0f, height * 0.55f, width, height, mGlassPaint);
        mGlassPaint.setShader(null);

        // inner rim highlight: a bright lip inset inside the tile adds glass depth
        mGlassBorderPaint.setStyle(Paint.Style.STROKE);
        mGlassBorderPaint.setStrokeWidth(Math.max(1f, mDensity * 0.7f));
        mGlassBorderPaint.setColor(novaAlpha(dark ? 0.14f : 0.24f, 0xFFFFFF));
        final float innerInset = mDensity * 1.4f;
        canvas.drawRoundRect(innerInset, innerInset, width - innerInset, height - innerInset,
                Math.max(0f, radius - innerInset), Math.max(0f, radius - innerInset),
                mGlassBorderPaint);

        if (mGlassRipple && pressAmount > 0.01f) {
            final float rippleRadius = Math.max(width, height) * (0.22f + 0.62f * pressAmount);
            mGlassPaint.setShader(new RadialGradient(width * 0.5f, height * 0.5f, rippleRadius,
                    novaAlpha(0.20f * pressAmount, 0xFFFFFF), novaAlpha(0f, 0xFFFFFF),
                    Shader.TileMode.CLAMP));
            canvas.drawRect(0f, 0f, width, height, mGlassPaint);
            mGlassPaint.setShader(null);
        }
        canvas.restore();

        // hairline rim
        mGlassBorderPaint.setStyle(Paint.Style.STROKE);
        mGlassBorderPaint.setStrokeWidth(Math.max(1f, mDensity * 0.8f));
        mGlassBorderPaint.setColor(action
                ? novaAlpha(0.55f + 0.25f * pressAmount, 0xFFFFFF)
                : novaAlpha((dark ? 0.22f : 0.44f) + 0.20f * pressAmount, 0xFFFFFF));
        final float inset = mGlassBorderPaint.getStrokeWidth() * 0.5f;
        canvas.drawRoundRect(inset, inset, width - inset, height - inset,
                radius - inset, radius - inset, mGlassBorderPaint);
    }

    // Draw key background.
    protected void onDrawKeyBackground(@NonNull final Key key, @NonNull final Canvas canvas,
            @NonNull final Drawable background) {
        final int keyWidth = key.getDrawWidth();
        final int keyHeight = key.getHeight();
        final int bgWidth, bgHeight, bgX, bgY;
        if (key.needsToKeepBackgroundAspectRatio(mDefaultKeyLabelFlags)
                // HACK: To disable expanding normal/functional key background.
                && !key.hasCustomActionLabel()) {
            bgWidth = (int) (background.getIntrinsicWidth() * mIconScaleFactor);
            bgHeight = (int) (background.getIntrinsicHeight() * mIconScaleFactor);
            bgX = (keyWidth - bgWidth) / 2;
            bgY = (keyHeight - bgHeight) / 2;
        } else {
            final Rect padding = mKeyBackgroundPadding;
            bgWidth = keyWidth + padding.left + padding.right;
            bgHeight = keyHeight + padding.top + padding.bottom;
            bgY = -padding.top;
            bgX = -padding.left;
        }
        background.setBounds(0, 0, bgWidth, bgHeight);
        canvas.translate(bgX, bgY);
        background.draw(canvas);
        canvas.translate(-bgX, -bgY);
    }

    // Draw key top visuals.
    protected void onDrawKeyTopVisuals(@NonNull final Key key, @NonNull final Canvas canvas,
            @NonNull final Paint paint, @NonNull final KeyDrawParams params) {
        final int keyWidth = key.getDrawWidth();
        final int keyHeight = key.getHeight();
        final float centerX = keyWidth * 0.5f;
        final float centerY = keyHeight * 0.5f;

        // Draw key label.
        final Keyboard keyboard = getKeyboard();
        final Drawable icon = (keyboard == null) ? null
                : key.getIcon(keyboard.mIconsSet, params.mAnimAlpha);
        float labelX = centerX;
        float labelBaseline = centerY;
        final String label = key.getLabel();
        if (label != null) {
            paint.setTypeface(KeyboardTypeface.resolve(label, key.selectTypeface(params)));
            paint.setTextSize(mLabelTextSizeOverride > 0 ? mLabelTextSizeOverride : key.selectTextSize(params) * mFontSizeMultiplier);
            final float labelCharHeight = TypefaceUtils.getReferenceCharHeight(paint);
            final float labelCharWidth = TypefaceUtils.getReferenceCharWidth(paint);

            // Vertical label text alignment.
            labelBaseline = centerY + labelCharHeight / 2.0f;

            // Horizontal label text alignment
            if (key.isAlignLabelOffCenter() && mShowsHints) {
                // The label is placed off center of the key. Currently used only on "phone number" layout
                // to have letter hints shown nicely. We don't want to align it off center if hints are off.
                // use a non-negative number to avoid label starting left of the letter for high keyboard scale on holo phone layout
                labelX = Math.max(0f, centerX + params.mLabelOffCenterRatio * labelCharWidth);
                paint.setTextAlign(Align.LEFT);
            } else {
                labelX = centerX;
                paint.setTextAlign(Align.CENTER);
            }
            if (key.needsAutoXScale()) {
                final int width;
                if (key.needsToKeepBackgroundAspectRatio(mDefaultKeyLabelFlags)) {
                    // make sure the text stays inside bounds of background drawable
                    Drawable bg = key.selectBackgroundDrawable(mKeyBackground, mFunctionalKeyBackground, mSpacebarBackground, mActionKeyBackground);
                    width = Math.min(bg.getBounds().bottom, bg.getBounds().right);
                } else width = keyWidth;
                final float ratio = Math.min(1.0f, (width * MAX_LABEL_RATIO) / TypefaceUtils.getStringWidth(label, paint));
                if (key.needsAutoScale()) {
                    final float autoSize = paint.getTextSize() * ratio;
                    paint.setTextSize(autoSize);
                } else {
                    paint.setTextScaleX(ratio);
                }
            }

            if (key.isEnabled()) {
                if (StringUtilsKt.isEmoji(label))
                    paint.setColor(key.selectTextColor(params) | 0xFF000000); // ignore alpha for emojis (though actually color isn't applied anyway and we could just set white)
                else if (key.hasActionKeyBackground())
                    paint.setColor(mNovaGlass && !isIdleIosActionKey(key)
                            ? NOVA_NEON_INK : mColors.get(ColorType.ACTION_KEY_ICON));
                else if (this instanceof EmojiPageKeyboardView)
                    paint.setColor(mColors.get(ColorType.EMOJI_KEY_TEXT));
                else if (this instanceof PopupKeysKeyboardView)
                    paint.setColor(mColors.get(ColorType.POPUP_KEY_TEXT));
                else
                    paint.setColor(key.selectTextColor(params));
                // Set a drop shadow for the text if the shadow radius is positive value.
                if (mKeyTextShadowRadius > 0.0f) {
                    paint.setShadowLayer(mKeyTextShadowRadius, 0.0f, 0.0f, params.mTextShadowColor);
                } else {
                    paint.clearShadowLayer();
                }
            } else {
                // Make label invisible
                paint.setColor(Color.TRANSPARENT);
                paint.clearShadowLayer();
            }
            blendAlpha(paint, params.mAnimAlpha);
            canvas.drawText(label, 0, label.length(), labelX, labelBaseline, paint);
            // Turn off drop shadow and reset x-scale.
            paint.clearShadowLayer();
            paint.setTextScaleX(1.0f);
        }

        // Draw hint label.
        String hintLabel = key.getHintLabel();
        Drawable hintIcon = (keyboard == null || !mShowsHints || hintLabel != null) ? null
                        : key.getHintIcon(keyboard.mIconsSet, params.mAnimAlpha);
        if (hintLabel != null && mShowsHints) {
            paint.setTextSize(key.selectHintTextSize(params) * mHintFontSizeMultiplier);
            paint.setColor(key.selectHintTextColor(params));
            paint.setTypeface(KeyboardTypeface.resolve(hintLabel, Typeface.DEFAULT_BOLD));
            blendAlpha(paint, params.mAnimAlpha);
            final float labelCharHeight = TypefaceUtils.getReferenceCharHeight(paint);
            final float labelCharWidth = TypefaceUtils.getReferenceCharWidth(paint);
            final boolean isFunctionalKeyAndRoundedStyle = mColors.getThemeStyle().equals(STYLE_ROUNDED) && key.hasFunctionalBackground();
            final float hintX, hintBaseline;
            if (key.hasHintLabel()) {
                // The hint label is placed just right of the key label. Used mainly on
                // "phone number" layout.
                hintX = labelX + params.mHintLabelOffCenterRatio * labelCharWidth;
                if (key.isAlignHintLabelToBottom(mDefaultKeyLabelFlags)) {
                    hintBaseline = labelBaseline;
                } else {
                    hintBaseline = centerY + labelCharHeight / 2.0f;
                }
                paint.setTextAlign(Align.LEFT);
                // shrink hint label before it's off the key
                // looks bad, but still better than the alternative
                final float ratio = Math.min(1.0f, (keyWidth - hintX) * 0.95f / TypefaceUtils.getStringWidth(hintLabel, paint));
                final float autoSize = paint.getTextSize() * ratio;
                paint.setTextSize(autoSize);
            } else if (key.hasShiftedLetterHint()) {
                // The hint label is placed at top-right corner of the key. Used mainly on tablet.
                hintX = keyWidth - mKeyShiftedLetterHintPadding - labelCharWidth / 2.0f;
                paint.getFontMetrics(mFontMetrics);
                hintBaseline = -mFontMetrics.top;
                paint.setTextAlign(Align.CENTER);
            } else { // key.hasHintLetter()
                // The hint letter is placed at top-right corner of the key. Used mainly on phone.
                final float hintDigitWidth = TypefaceUtils.getReferenceDigitWidth(paint);
                final float hintLabelWidth = TypefaceUtils.getStringWidth(hintLabel, paint);
                hintBaseline = -paint.ascent();
                hintX = isFunctionalKeyAndRoundedStyle
                        ? keyWidth - hintBaseline
                        : keyWidth - mKeyHintLetterPadding - Math.max(hintDigitWidth, hintLabelWidth) / 2.0f;
                paint.setTextAlign(Align.CENTER);
            }
            final float adjustmentY = isFunctionalKeyAndRoundedStyle
                    ? hintBaseline * 0.5f
                    : params.mHintLabelVerticalAdjustment * labelCharHeight;
            canvas.drawText(hintLabel, 0, hintLabel.length(), hintX, hintBaseline + adjustmentY, paint);
        } else if (hintIcon != null) {
            int iconSize = (int) (key.selectHintTextSize(params) * mHintFontSizeMultiplier);
            boolean isFunctionalKeyAndRoundedStyle = mColors.getThemeStyle().equals(STYLE_ROUNDED) && (key.hasFunctionalBackground() || key.hasActionKeyBackground());
            float hintX, hintBaseline;
            if (key.hasHintLabel()) {
                // The hint icon is placed just right of the key label. Used mainly on "phone number" layout.
                hintX = labelX + params.mHintLabelOffCenterRatio * iconSize;
                hintBaseline = centerY + iconSize / 2.0f;
            } else if (key.hasShiftedLetterHintIcon()) {
                // The hint label is placed at top-right corner of the key. Used mainly on tablet.
                hintX = keyWidth - mKeyShiftedLetterHintPadding - iconSize / 2.0f;
                paint.getFontMetrics(mFontMetrics);
                hintBaseline = -mFontMetrics.top;
            } else { // key.hasHintLetter()
                // The hint letter is placed at top-right corner of the key. Used mainly on phone.
                hintBaseline = 0;
                hintX = isFunctionalKeyAndRoundedStyle
                        ? keyWidth - iconSize * 1.5f
                        : keyWidth - mKeyHintLetterPadding - iconSize;
            }
            float adjustmentY = isFunctionalKeyAndRoundedStyle
                                      ? iconSize * 0.5f
                                      : params.mHintLabelVerticalAdjustment * iconSize;
            hintIcon.setColorFilter(key.selectHintTextColor(params), PorterDuff.Mode.MULTIPLY);
            drawIcon(canvas, hintIcon, (int)hintX, (int)(hintBaseline + adjustmentY), iconSize, iconSize);
        } else if (key.getPopupKeys() != null && ! key.hasNoPanelAutoPopupKey()
                        && (key.hasActionKeyBackground() || key.getBackgroundType() == Key.BACKGROUND_TYPE_FUNCTIONAL)) {
            drawKeyPopupHint(key, canvas, paint, params);
        }

        // Draw key icon.
        if (label == null && icon != null) {
            int iconWidth = key.getCode() == Constants.CODE_SPACE && icon instanceof NinePatchDrawable
                ? (int) (keyWidth * mSpacebarIconWidthRatio * mIconScaleFactor)
                : (int) (Math.min(icon.getIntrinsicWidth(), keyWidth) * mIconScaleFactor);
            int iconHeight = (int) (icon.getIntrinsicHeight() * mIconScaleFactor);
            int iconY = key.isAlignIconToBottom()
                ? keyHeight - iconHeight
                : (keyHeight - iconHeight) / 2; // Align vertically center.
            int iconX = (keyWidth - iconWidth) / 2; // Align horizontally center.
            setKeyIconColor(key, icon, keyboard);
            drawIcon(canvas, icon, iconX, iconY, iconWidth, iconHeight);
        }
    }

    // Draw popup hint "..." at the center or bottom right corner of the key, depending on style.
    protected void drawKeyPopupHint(@NonNull final Key key, @NonNull final Canvas canvas,
            @NonNull final Paint paint, @NonNull final KeyDrawParams params) {
        if (TextUtils.isEmpty(mKeyPopupHintLetter)) {
            return;
        }
        final int keyWidth = key.getDrawWidth();
        final int keyHeight = key.getHeight();
        final float labelCharWidth = TypefaceUtils.getReferenceCharWidth(paint);
        final float hintX;
        final float hintBaseline = paint.ascent();
        paint.setTypeface(params.mTypeface);
        paint.setTextSize(params.mHintLetterSize);
        paint.setColor(params.mHintLabelColor);
        paint.setTextAlign(Align.CENTER);
        if (mColors.getThemeStyle().equals(STYLE_ROUNDED)) {
            if (key.getBackgroundType() == Key.BACKGROUND_TYPE_SPACEBAR)
                hintX = keyWidth + hintBaseline + labelCharWidth * 0.1f;
            else
                hintX = key.hasFunctionalBackground() || key.hasActionKeyBackground() ? keyWidth / 2.0f : keyWidth - mKeyHintLetterPadding - labelCharWidth / 2.0f;
        } else {
            hintX = keyWidth - mKeyHintLetterPadding - TypefaceUtils.getReferenceCharWidth(paint) / 2.0f;
        }
        final float hintY = keyHeight - mKeyPopupHintLetterPadding;
        canvas.drawText(mKeyPopupHintLetter, hintX, hintY, paint);
    }

    protected static void drawIcon(@NonNull final Canvas canvas,@NonNull final Drawable icon,
            final int x, final int y, final int width, final int height) {
        canvas.translate(x, y);
        icon.setBounds(0, 0, width, height);
        icon.draw(canvas);
        canvas.translate(-x, -y);
    }

    public Paint newLabelPaint(@Nullable final Key key) {
        final Paint paint = new Paint();
        paint.setAntiAlias(true);
        if (key == null) {
            paint.setTypeface(mKeyDrawParams.mTypeface);
            paint.setTextSize(mKeyDrawParams.mLabelSize);
        } else {
            paint.setColor(key.selectTextColor(mKeyDrawParams));
            paint.setTypeface(key.selectTypeface(mKeyDrawParams));
            paint.setTextSize(key.selectTextSize(mKeyDrawParams) * mFontSizeMultiplier);
        }
        return paint;
    }

    /**
     * Requests a redraw of the entire keyboard. Calling {@link #invalidate} is not sufficient
     * because the keyboard renders the keys to an off-screen buffer and an invalidate() only
     * draws the cached buffer.
     * @see #invalidateKey(Key)
     */
    public void invalidateAllKeys() {
        mInvalidatedKeys.clear();
        mInvalidateAllKeys = true;
        invalidate();
    }

    /**
     * Invalidates a key so that it will be redrawn on the next repaint. Use this method if only
     * one key is changing it's content. Any changes that affect the position or size of the key
     * may not be honored.
     * @param key key in the attached {@link Keyboard}.
     * @see #invalidateAllKeys
     */
    public void invalidateKey(@Nullable final Key key) {
        if (mInvalidateAllKeys || key == null) {
            return;
        }
        mInvalidatedKeys.add(key);
        final int x = key.getX() + getPaddingLeft();
        final int y = key.getY() + getPaddingTop();
        invalidate(x, y, x + key.getWidth(), y + key.getHeight());
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        freeOffscreenBuffer();
        if (mGlassPressAnimator != null) {
            mGlassPressAnimator.cancel();
            mGlassPressAnimator = null;
        }
    }

    /** Called by {@link MainKeyboardView} when a key goes down, to animate the glass tile. */
    public void onNovaKeyPressed(@NonNull final Key key) {
        if (!mNovaGlass) return;
        animateGlassPress(key, true);
    }

    /** Called by {@link MainKeyboardView} when a key is released. */
    public void onNovaKeyReleased(@NonNull final Key key) {
        if (!mNovaGlass) return;
        animateGlassPress(key, false);
    }

    private void animateGlassPress(@NonNull final Key key, final boolean down) {
        if (!mPressAnimation || mReducedMotion) {
            if (down) mGlassPressProgress.put(key, 1f);
            else mGlassPressProgress.remove(key);
            invalidateKey(key);
            return;
        }
        if (mGlassPressAnimator != null) {
            mGlassPressAnimator.cancel();
            mGlassPressAnimator = null;
            if (mGlassAnimatedKey != null && mGlassAnimatedKey != key) {
                mGlassPressProgress.remove(mGlassAnimatedKey);
                invalidateKey(mGlassAnimatedKey);
            }
        }
        final Float current = mGlassPressProgress.get(key);
        final float start = current != null ? current : (down ? 0f : 1f);
        final float end = down ? 1f : 0f;
        if (Math.abs(end - start) < 0.01f) {
            if (down) mGlassPressProgress.put(key, 1f);
            else mGlassPressProgress.remove(key);
            invalidateKey(key);
            return;
        }
        mGlassAnimatedKey = key;
        final ValueAnimator animator = ValueAnimator.ofFloat(start, end);
        animator.setDuration((long) ((down ? 85 : 135) / mAnimationSpeed));
        animator.setInterpolator(down ? new DecelerateInterpolator() : new AccelerateInterpolator());
        animator.addUpdateListener(animation -> {
            final float value = (float) animation.getAnimatedValue();
            if (value <= 0.001f && !key.isPressed()) mGlassPressProgress.remove(key);
            else mGlassPressProgress.put(key, value);
            invalidateKey(key);
        });
        mGlassPressAnimator = animator;
        animator.start();
    }

    /** iOS: go / search / send are grey with a dimmed icon until the field contains text */
    private boolean isIdleIosActionKey(final Key key) {
        return key.hasActionKeyBackground() && !(this instanceof PopupKeysKeyboardView)
                && KeyboardTheme.STYLE_IOS.equals(mColors.getThemeStyle()) && IosActionKeyState.instance.getIdle();
    }

    public void setLabelTextSizeOverride(final float textSize) {
        mLabelTextSizeOverride = textSize;
        invalidateAllKeys();
    }

    public void deallocateMemory() {
        freeOffscreenBuffer();
    }

    private void setKeyIconColor(Key key, Drawable icon, Keyboard keyboard) {
        if (isIdleIosActionKey(key)) {
            mColors.setColor(icon, ColorType.KEY_ICON);
            icon.setAlpha(Constants.Color.ALPHA_OPAQUE / 2);
            return;
        }
        icon.setAlpha(Constants.Color.ALPHA_OPAQUE);
        if (key.hasActionKeyBackground()) {
            mColors.setColor(icon, ColorType.ACTION_KEY_ICON);
            if (mNovaGlass) icon.setTint(NOVA_NEON_INK);
        } else if (key.isShift() && keyboard != null) {
            if (keyboard.mId.getElement().isAlphabetShifted())
                mColors.setColor(icon, ColorType.SHIFT_KEY_ICON);
            else
                mColors.setColor(icon, ColorType.KEY_ICON); // normal key if not shifted
        } else if (key.getBackgroundType() != Key.BACKGROUND_TYPE_NORMAL) {
            mColors.setColor(icon, ColorType.KEY_ICON);
        } else if (this instanceof PopupKeysKeyboardView) {
            mColors.setColor(icon, ColorType.POPUP_KEY_ICON);
        } else if (key.getCode() == Constants.CODE_SPACE || key.getCode() == KeyCode.ZWNJ) {
            // set color of default number pad space bar icon for Holo style, or for zero-width non-joiner (zwnj) on some layouts like nepal
            mColors.setColor(icon, ColorType.KEY_ICON);
        } else {
            mColors.setColor(icon, ColorType.KEY_TEXT);
        }
    }

}
