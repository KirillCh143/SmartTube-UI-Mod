package com.liskovsoft.smartyoutubetv2.tv.ui.channel;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;

import androidx.annotation.NonNull;

import com.bumptech.glide.load.engine.bitmap_recycle.BitmapPool;
import com.bumptech.glide.load.resource.bitmap.BitmapTransformation;

import java.nio.charset.Charset;
import java.security.MessageDigest;

/**
 * Fits a channel banner into the banner frame of the channel page.
 * <ul>
 * <li>Standard banner (16:9, 2560x1440): its central strip, like the web shows it</li>
 * <li>A picture close to the frame proportions: center crop</li>
 * <li>Other proportions: the whole picture in the middle over a blurred copy of itself</li>
 * </ul>
 */
public class ChannelBannerTransformation extends BitmapTransformation {
    private static final String ID = "com.liskovsoft.smartyoutubetv2.tv.ui.channel.ChannelBannerTransformation.2";
    private static final byte[] ID_BYTES = ID.getBytes(Charset.forName("UTF-8"));
    private static final float BANNER_ASPECT = 16f / 9;
    private static final float CROP_TOLERANCE = 0.15f;
    private static final int BLUR_DOWNSCALE = 16;
    private static final int BLUR_PASSES = 4;
    private static final int BLUR_DIM_COLOR = 0x40000000;

    @Override
    protected Bitmap transform(@NonNull BitmapPool pool, @NonNull Bitmap source, int outWidth, int outHeight) {
        int width = source.getWidth();
        int height = source.getHeight();

        if (width <= 0 || height <= 0 || outWidth <= 0 || outHeight <= 0) {
            return source;
        }

        float frameAspect = outWidth / (float) outHeight;
        float aspect = width / (float) height;

        Bitmap result = pool.get(outWidth, outHeight, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(result);
        Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
        RectF frame = new RectF(0, 0, outWidth, outHeight);

        if (Math.abs(aspect - BANNER_ASPECT) < 0.05f) {
            // The strip in the middle, full width
            float stripHeight = Math.min(height, width / frameAspect);
            int top = Math.round((height - stripHeight) / 2);
            canvas.drawBitmap(source, new Rect(0, top, width, top + Math.round(stripHeight)), frame, paint);
        } else if (Math.abs(aspect / frameAspect - 1) <= CROP_TOLERANCE) {
            canvas.drawBitmap(source, centerCropRect(width, height, frameAspect), frame, paint);
        } else {
            drawBlurred(pool, canvas, source, outWidth, outHeight, frameAspect, paint);
            canvas.drawColor(BLUR_DIM_COLOR);

            float scale = Math.min(outWidth / (float) width, outHeight / (float) height);
            float fitWidth = width * scale;
            float fitHeight = height * scale;
            float left = (outWidth - fitWidth) / 2;
            float top = (outHeight - fitHeight) / 2;
            canvas.drawBitmap(source, null, new RectF(left, top, left + fitWidth, top + fitHeight), paint);
        }

        canvas.setBitmap(null);

        return result;
    }

    /**
     * Blur: the picture is scaled down a lot, box blurred there (cheap at this size) and scaled up again with the bilinear filter
     */
    private static void drawBlurred(BitmapPool pool, Canvas canvas, Bitmap source, int outWidth, int outHeight, float frameAspect, Paint paint) {
        int smallWidth = Math.max(8, outWidth / BLUR_DOWNSCALE);
        int smallHeight = Math.max(4, outHeight / BLUR_DOWNSCALE);
        int middleWidth = Math.max(smallWidth, outWidth / 4);
        int middleHeight = Math.max(smallHeight, outHeight / 4);

        Bitmap small = pool.get(smallWidth, smallHeight, Bitmap.Config.ARGB_8888);
        Canvas smallCanvas = new Canvas(small);
        smallCanvas.drawBitmap(source, centerCropRect(source.getWidth(), source.getHeight(), frameAspect),
                new RectF(0, 0, smallWidth, smallHeight), paint);
        smallCanvas.setBitmap(null);

        int[] pixels = new int[smallWidth * smallHeight];
        small.getPixels(pixels, 0, smallWidth, 0, 0, smallWidth, smallHeight);
        for (int i = 0; i < BLUR_PASSES; i++) {
            boxBlur(pixels, smallWidth, smallHeight);
        }
        small.setPixels(pixels, 0, smallWidth, 0, 0, smallWidth, smallHeight);

        Bitmap middle = pool.get(middleWidth, middleHeight, Bitmap.Config.ARGB_8888);
        Canvas middleCanvas = new Canvas(middle);
        middleCanvas.drawBitmap(small, null, new RectF(0, 0, middleWidth, middleHeight), paint);
        middleCanvas.setBitmap(null);

        canvas.drawBitmap(middle, null, new RectF(0, 0, outWidth, outHeight), paint);

        pool.put(small);
        pool.put(middle);
    }

    /**
     * One 3x3 box blur pass (the edges repeat the border pixels)
     */
    private static void boxBlur(int[] pixels, int width, int height) {
        int[] copy = pixels.clone();

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int r = 0, g = 0, b = 0;

                for (int dy = -1; dy <= 1; dy++) {
                    int row = Math.min(height - 1, Math.max(0, y + dy)) * width;
                    for (int dx = -1; dx <= 1; dx++) {
                        int color = copy[row + Math.min(width - 1, Math.max(0, x + dx))];
                        r += (color >> 16) & 0xFF;
                        g += (color >> 8) & 0xFF;
                        b += color & 0xFF;
                    }
                }

                pixels[y * width + x] = 0xFF000000 | ((r / 9) << 16) | ((g / 9) << 8) | (b / 9);
            }
        }
    }

    private static Rect centerCropRect(int width, int height, float frameAspect) {
        float aspect = width / (float) height;

        if (aspect > frameAspect) {
            int cropWidth = Math.round(height * frameAspect);
            int left = (width - cropWidth) / 2;
            return new Rect(left, 0, left + cropWidth, height);
        } else {
            int cropHeight = Math.round(width / frameAspect);
            int top = (height - cropHeight) / 2;
            return new Rect(0, top, width, top + cropHeight);
        }
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof ChannelBannerTransformation;
    }

    @Override
    public int hashCode() {
        return ID.hashCode();
    }

    @Override
    public void updateDiskCacheKey(@NonNull MessageDigest messageDigest) {
        messageDigest.update(ID_BYTES);
    }
}
