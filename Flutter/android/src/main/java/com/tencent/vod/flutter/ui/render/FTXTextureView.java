package com.tencent.vod.flutter.ui.render;

import android.content.Context;
import android.graphics.SurfaceTexture;
import android.view.Surface;
import android.view.TextureView;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.tencent.liteav.base.util.LiteavLog;
import com.tencent.vod.flutter.common.FTXPlayerConstants;
import com.tencent.vod.flutter.player.render.FTXPlayerRenderSurfaceHost;
import com.tencent.vod.flutter.player.render.FTXVodPlayerRenderHost;
import com.tencent.vod.flutter.player.render.gl.FTXEGLRender;
import com.tencent.vod.flutter.player.render.gl.GLSurfaceTools;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class FTXTextureView extends TextureView implements FTXRenderCarrier {
    private static final String TAG = "FTXTextureView";

    private FTXPlayerRenderSurfaceHost mPlayer;
    private Surface mSurface;
    private SurfaceTexture mSurfaceTexture;
    private  final GLSurfaceTools mGlSurfaceTools = new GLSurfaceTools();
    private long mRenderMode = FTXPlayerConstants.FTXRenderMode.FULL_FILL_CONTAINER;

    private int mVideoWidth = 0;
    private int mVideoHeight = 0;
    private int mViewWidth = 0;
    private int mViewHeight = 0;
    private float mRotation = 0;
    private FTXEGLRender mRender;
    // TextureView 的 buffer 真正被 Android View 消费后才会回调。不能把 EGL
    // swapBuffers 当作 Flutter PlatformView 已可见：二者之间仍可能隔一个合成帧。
    private volatile FTXEGLRender.OnFramePresentedListener mNextTextureFramePresented;
    private volatile FTXEGLRender.OnFramePresentedListener mNextDecodedTextureFramePresented;
    private final Object mLayoutLock = new Object();
    private final TextureViewInnerListener mSurfaceListenerDelegate = new TextureViewInnerListener(this);

    public FTXTextureView(@NonNull Context context) {
        super(context);
        initTextureView();
    }

    private void initTextureView() {
        setSurfaceTextureListener(mSurfaceListenerDelegate);
        mRender = new FTXEGLRender(1080, 720);
        // HDR not supported on TextureView.
    }

    @Override
    public void clearLastImg() {
        LiteavLog.i(TAG, "start clearLastImg, view:" + hashCode());
        if (null != mSurface) {
            mGlSurfaceTools.clearSurface(mSurface);
        }
    }

    @Override
    public void notifyVideoResolutionChanged(int videoWidth, int videoHeight) {
        synchronized (mLayoutLock) {
            if (mVideoWidth != videoWidth || mVideoHeight != videoHeight) {
                if (videoWidth >= 0) {
                    mVideoWidth = videoWidth;
                }
                if (videoHeight >= 0) {
                    mVideoHeight = videoHeight;
                }
                updateVideoRenderMode();
                LiteavLog.i(TAG, "notifyVideoResolutionChanged updateSize, mVideoWidth:"
                        + mVideoWidth + ",mVideoHeight:" + mVideoHeight);
            }
        }
    }

    @Override
    public void notifyTextureRotation(float rotation) {
        mRotation = rotation;
        if (null != mRender) {
            mRender.updateRotation(rotation);
        }
    }

    @Override
    public void updateRenderMode(long renderMode) {
        if (mRenderMode != renderMode) {
            mRenderMode = renderMode;
            updateVideoRenderMode();
        }
    }

    @Override
    public void requestLayoutSizeByContainerSize(int viewWidth, int viewHeight) {
        updateRenderSizeIfNeed(viewWidth, viewHeight);
        // redraw when layout size changed
        post(new Runnable() {
            @Override
            public void run() {
                reDrawVod(false);
            }
        });
    }

    public void updateVideoRenderMode() {
        LiteavLog.i(TAG, "updateVideoSize, mVideoWidth:" + mVideoWidth + ",mVideoHeight:"
                + mVideoHeight + ",renderMode:" + mRenderMode);
        if (null != mRender) {
            mRender.updateSizeAndRenderMode(mVideoWidth, mVideoHeight, mRenderMode);
        }
    }

    @Override
    public void bindPlayer(FTXPlayerRenderSurfaceHost surfaceHost) {
        LiteavLog.i(TAG, "called bindPlayer " + surfaceHost + ", view:" + FTXTextureView.this.hashCode());
        if (mPlayer == surfaceHost) {
            if (null != mPlayer) {
                Surface inputSurface = mRender.getInputSurface();
                if (null == inputSurface || !inputSurface.isValid()) {
                    // stopRender() can release the EGL input Surface while the
                    // PlatformView remains alive during an Activity switch.
                    // Recreate it from the current output Surface instead of
                    // rebinding the invalid object.
                    connectPlayer(surfaceHost);
                } else {
                    surfaceHost.setSurface(inputSurface);
                    updateRenderSizeIfCan();
                }
                LiteavLog.w(TAG, "bindPlayer interrupt ,player: " + surfaceHost + " is equal before, view:"
                        + FTXTextureView.this.hashCode());
            } else {
                mRender.stopRender();
            }
        } else {
            mPlayer = surfaceHost;
            connectPlayer(surfaceHost);
        }
        if (null != surfaceHost) {
            if (surfaceHost instanceof FTXVodPlayerRenderHost) {
                ((FTXVodPlayerRenderHost) surfaceHost).handleTRTCObj(this);
            }
            mRenderMode = surfaceHost.getPlayerRenderMode();
            mVideoWidth = surfaceHost.getVideoWidth();
            mVideoHeight = surfaceHost.getVideoHeight();
            updateVideoRenderMode();
            notifyTextureRotation(surfaceHost.getRotation());
            LiteavLog.i(TAG, "updateSize, mVideoWidth:" + mVideoWidth + ",mVideoHeight:"
                    + mVideoHeight + ",renderMode:" + mRenderMode + ",mRotation:" + mRotation);
        }
    }

    private void connectPlayer(FTXPlayerRenderSurfaceHost surfaceHost) {
        if (null != mSurfaceTexture && null != surfaceHost) {
            LiteavLog.i(TAG, "bindPlayer suc,player: " + surfaceHost + ", view:"
                    + FTXTextureView.this.hashCode());
            if (mSurface.isValid()) {
                updateHostSurface(mSurface);
                updateRenderSizeIfCan();
            } else {
                LiteavLog.w(TAG, "bindPlayer interrupt ,mSurface: " + mSurface + " is inValid, view:"
                        + FTXTextureView.this.hashCode());
            }
        }
    }

    @Deprecated
    @Override
    public void setSurfaceTextureListener(@Nullable SurfaceTextureListener listener) {
//        super.setSurfaceTextureListener(listener);
        if (listener instanceof TextureViewInnerListener) {
            super.setSurfaceTextureListener(listener);
        }
    }

    private void updateRenderSizeIfCan() {
        if (null != getParent()) {
            ViewGroup viewGroup = (ViewGroup) getParent();
            int width = viewGroup.getWidth();
            int height = viewGroup.getHeight();
            updateRenderSizeIfNeed(width, height);
        }
    }

    private void updateRenderSizeIfNeed(int width, int height) {
        if (mViewWidth != width || mViewHeight != height) {
            mViewWidth = width;
            mViewHeight = height;
            LiteavLog.i(TAG, "updateRenderSizeIfNeed, width:" + width + ",height:" + height);
            mRender.setViewPortSize(width, height);
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        LiteavLog.i(TAG, "target onDetachedFromWindow,view:" + hashCode());
        mNextTextureFramePresented = null;
        mNextDecodedTextureFramePresented = null;
        mRender.stopRender();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        LiteavLog.i(TAG, "target onAttachedToWindow,view:" + hashCode());
        // detach 会 stopRender：它同时结束 EGL 线程并释放给解码器的输入 Surface。
        // Flutter AndroidView 在全屏路由往返时可复用同一个 TextureView；若此处不重建
        // 渲染链路，TXVod 的音频能 resume，但后续视频帧永远不会再被消费和提交。
        if (mPlayer != null && mSurface != null && mSurface.isValid()) {
            updateHostSurface(mSurface);
            updateRenderSizeIfCan();
        }
    }

    @Override
    public void setSurfaceTexture(@NonNull SurfaceTexture surfaceTexture) {
        super.setSurfaceTexture(surfaceTexture);
        updateSurfaceTexture(surfaceTexture);
    }

    private void updateHostSurface(Surface surface) {
        if (null != mPlayer) {
            LiteavLog.i(TAG, "updateHostSurface start, view=" + hashCode()
                    + ", surface=" + (surface == null ? "null" : surface.hashCode())
                    + ", player=" + mPlayer.hashCode()
                    + ", thread=" + Thread.currentThread().getName());
            if (!mRender.initOpengl(surface)) {
                LiteavLog.e(TAG, "updateHostSurface failed to init EGL, view=" + hashCode()
                        + ", surface=" + (surface == null ? "null" : surface.hashCode())
                        + ", player=" + mPlayer.hashCode()
                        + ", thread=" + Thread.currentThread().getName());
                return;
            }
            mPlayer.setSurface(mRender.getInputSurface());
            mRender.startRender();
        }
    }

    private void applySurfaceConfig(SurfaceTexture surfaceTexture, int width, int height) {
        updateSurfaceTexture(surfaceTexture);
    }

    private void updateSurfaceTexture(SurfaceTexture surfaceTexture) {
        if (mSurfaceTexture != surfaceTexture && null != surfaceTexture) {
            LiteavLog.v(TAG, "surfaceTexture is updated:" + surfaceTexture);
            mSurfaceTexture = surfaceTexture;
            mSurface = new Surface(surfaceTexture);
            updateHostSurface(mSurface);
        }
    }

    @Override
    public void destroyRender() {
        mRender.stopRender();
        setSurfaceTextureListener(null);
    }

    @Override
    public void reDrawVod(boolean isForcePullFrame) {
        reDrawVod(isForcePullFrame, null);
    }

    @Override
    public void reDrawVod(
            boolean isForcePullFrame,
            final FTXEGLRender.OnFramePresentedListener onFramePresented) {
        if (null != mRender) {
            // 回调必须在 onSurfaceTextureUpdated 中触发，那里才是 TextureView 已接收
            // 到 buffer 的边界；EGL 的 swapBuffers 成功尚不足以代表 Flutter 可见。
            mRender.refreshRender(isForcePullFrame,
                    new FTXEGLRender.OnFramePresentedListener() {
                        @Override
                        public void onFramePresented(boolean presented) {
                            if (onFramePresented == null) return;
                            if (!presented) {
                                onFramePresented.onFramePresented(false);
                                return;
                            }
                            mNextTextureFramePresented = onFramePresented;
                        }
                    });
        }
    }

    @Override
    public void awaitNextDecodedFramePresented(
            final FTXEGLRender.OnFramePresentedListener onFramePresented) {
        if (mRender == null || onFramePresented == null) return;
        mRender.awaitNextDecodedFramePresented(
                new FTXEGLRender.OnFramePresentedListener() {
                    @Override
                    public void onFramePresented(boolean presented) {
                        if (!presented) {
                            onFramePresented.onFramePresented(false);
                            return;
                        }
                        mNextDecodedTextureFramePresented = onFramePresented;
                    }
                });
    }

    @Override
    public void addSurfaceTextureListener(FTXCarrierSurfaceListener listener) {
        if (null != listener && !mSurfaceListenerDelegate.mExternalSurfaceListeners.contains(listener)) {
            mSurfaceListenerDelegate.mExternalSurfaceListeners.add(listener);
        }
    }

    @Override
    public void removeSurfaceTextureListener(FTXCarrierSurfaceListener listener) {
        if (null != listener) {
            mSurfaceListenerDelegate.mExternalSurfaceListeners.remove(listener);
        }
    }

    @Override
    public void removeAllSurfaceListener() {
        mSurfaceListenerDelegate.mExternalSurfaceListeners.clear();
    }

    @Override
    public void enableTRTCCloud(boolean enable, FTXEGLRender.OnFrameCopyListener listener) {
        mRender.setEnableFrameCopy(enable, listener);
    }

    private static class TextureViewInnerListener implements SurfaceTextureListener {

        private final List<FTXCarrierSurfaceListener> mExternalSurfaceListeners = new CopyOnWriteArrayList<>();
        private final FTXTextureView mContainer;

        public TextureViewInnerListener(FTXTextureView container) {
            mContainer = container;
        }

        @Override
        public void onSurfaceTextureAvailable(@NonNull SurfaceTexture surfaceTexture, int width, int height) {
            LiteavLog.i(TAG, "onSurfaceTextureAvailable, view=" + mContainer.hashCode()
                    + ", texture=" + surfaceTexture.hashCode()
                    + ", size=" + width + "x" + height
                    + ", thread=" + Thread.currentThread().getName());
            mContainer.applySurfaceConfig(surfaceTexture, width, height);
            mContainer.updateRenderSizeIfCan();
            for (FTXCarrierSurfaceListener listener : mExternalSurfaceListeners) {
                listener.onSurfaceTextureAvailable(mContainer.mSurface);
            }
        }

        @Override
        public void onSurfaceTextureSizeChanged(@NonNull SurfaceTexture surface, int width, int height) {
            LiteavLog.i(TAG, "onSurfaceTextureSizeChanged, view=" + mContainer.hashCode()
                    + ", texture=" + surface.hashCode() + ", size=" + width + "x" + height
                    + ", thread=" + Thread.currentThread().getName());
            mContainer.applySurfaceConfig(surface, width, height);
            // resize is truly completed at this moment, sync viewport with real size and force redraw
            if (null != mContainer.mRender) {
                mContainer.mRender.setViewPortSize(width, height);
            }
            mContainer.reDrawVod(true);
        }

        @Override
        public boolean onSurfaceTextureDestroyed(@NonNull SurfaceTexture surface) {
            LiteavLog.i(TAG, "onSurfaceTextureDestroyed start, view=" + mContainer.hashCode()
                    + ", texture=" + surface.hashCode()
                    + ", outputSurface=" + (mContainer.mSurface == null ? "null" : mContainer.mSurface.hashCode())
                    + ", thread=" + Thread.currentThread().getName());
            // SurfaceTexture destruction can race with onDetachedFromWindow.
            // stopRender is idempotent and uses the same EGL lifecycle lock,
            // so the old EGL surface is fully torn down before a new one can
            // be initialized from onSurfaceTextureAvailable.
            mContainer.mRender.stopRender();
            for (FTXCarrierSurfaceListener listener : mExternalSurfaceListeners) {
                listener.onSurfaceTextureDestroyed(mContainer.mSurface);
            }
            if (mContainer.mSurface != null) {
                mContainer.mSurface.release();
            }
            mContainer.mSurface = null;
            mContainer.mSurfaceTexture = null;
            LiteavLog.i(TAG, "onSurfaceTextureDestroyed end, view=" + mContainer.hashCode()
                    + ", texture=" + surface.hashCode()
                    + ", thread=" + Thread.currentThread().getName());
            return false;
        }

        @Override
        public void onSurfaceTextureUpdated(@NonNull SurfaceTexture surface) {
            final FTXEGLRender.OnFramePresentedListener decodedListener =
                    mContainer.mNextDecodedTextureFramePresented;
            if (decodedListener != null) {
                mContainer.mNextDecodedTextureFramePresented = null;
                decodedListener.onFramePresented(true);
            }
            final FTXEGLRender.OnFramePresentedListener listener =
                    mContainer.mNextTextureFramePresented;
            if (listener == null) {
                return;
            }
            mContainer.mNextTextureFramePresented = null;
            listener.onFramePresented(true);
        }
    }
}
