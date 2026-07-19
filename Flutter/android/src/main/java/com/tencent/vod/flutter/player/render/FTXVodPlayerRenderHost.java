// Copyright (c) 2022 Tencent. All rights reserved.

package com.tencent.vod.flutter.player.render;

import android.view.Surface;

import com.tencent.liteav.base.util.LiteavLog;
import com.tencent.rtmp.TXVodPlayer;
import com.tencent.vod.flutter.player.FTXBasePlayer;
import com.tencent.vod.flutter.ui.render.FTXRenderCarrier;
import com.tencent.vod.flutter.ui.render.FTXRenderView;

public abstract class FTXVodPlayerRenderHost extends FTXBasePlayer implements FTXPlayerRenderHost
        , FTXPlayerRenderSurfaceHost {

    private static final String TAG = "FTXVodPlayerRenderHost";

    protected FTXRenderCarrier mRenderCarrier;
    protected FTXRenderView mCurRenderView;

    @Override
    public void setUpPlayerView(FTXRenderView renderView) {
        if (null != renderView) {
            LiteavLog.i(TAG, "start setUpPlayerView, viewId=" + renderView.getViewId()
                    + ", previousViewId=" + getAttachedViewId()
                    + ", player=" + hashCode()
                    + ", thread=" + Thread.currentThread().getName());
            mCurRenderView = renderView;
            attachRenderView(renderView.getViewId());
            renderView.setPlayer(this);
        } else {
            LiteavLog.w(TAG, "start setUpPlayerView met null view, reset player, player:" + hashCode());
            int attachedViewId = getAttachedViewId();
            if (attachedViewId != -1) {
                detachRenderView(attachedViewId);
            } else {
                mCurRenderView = null;
                setRenderView(null);
            }
        }
    }

    @Override
    public void detachRenderView(int viewId) {
        if (!isAttachedToRenderView(viewId)) {
            LiteavLog.i(TAG, "ignore detach for stale viewId:" + viewId
                    + ", currentViewId:" + getAttachedViewId() + ", player:" + hashCode());
            return;
        }
        LiteavLog.i(TAG, "detachRenderView, viewId=" + viewId + ", player=" + hashCode()
                + ", thread=" + Thread.currentThread().getName());
        setRenderView(null);
        mCurRenderView = null;
        clearAttachedRenderView(viewId);
    }

    @Override
    public void setRenderView(FTXRenderCarrier textureView) {
        if (null != textureView) {
            LiteavLog.i(TAG, "start bind Player, view=" + textureView.hashCode()
                    + ", attachedViewId=" + getAttachedViewId()
                    + ", player=" + hashCode()
                    + ", thread=" + Thread.currentThread().getName());
            textureView.bindPlayer(this);
            mRenderCarrier = textureView;
        } else {
            LiteavLog.i(TAG, "setRenderView met a null textureView, player:" + hashCode());
            removeRenderView();
        }
    }

    @Override
    public void setSurface(Surface surface) {
        final TXVodPlayer vodPlayer = getVodPlayer();
        if (null != vodPlayer) {
            LiteavLog.w(TAG, "start setSurface: " + surface + ", player:" + hashCode());
            vodPlayer.setSurface(surface);
        } else {
            LiteavLog.w(TAG, "setSurface met a null player, player:" + hashCode());
        }
    }

    private void removeRenderView() {
        LiteavLog.i(TAG, "start removeRenderView, view="
                + (mRenderCarrier == null ? "null" : mRenderCarrier.hashCode())
                + ", attachedViewId=" + getAttachedViewId()
                + ", player=" + hashCode()
                + ", thread=" + Thread.currentThread().getName());
        if (null != mRenderCarrier) {
            mRenderCarrier.bindPlayer(null);
        }
        final TXVodPlayer vodPlayer = getVodPlayer();
        if (null != vodPlayer) {
            vodPlayer.setSurface(null);
        }
        mRenderCarrier = null;
    }

    protected void updateTextureRenderMode(long renderMode) {
        if (null != mRenderCarrier) {
            mRenderCarrier.updateRenderMode(renderMode);
        }
    }

    protected void notifyTextureResolution(int videoWidth, int videoHeight) {
        if (null != mRenderCarrier) {
            mRenderCarrier.notifyVideoResolutionChanged(videoWidth, videoHeight);
        }
    }

    protected void notifyTextureRotation(float rotation) {
        if (null != mRenderCarrier) {
            mRenderCarrier.notifyTextureRotation(rotation);
        }
    }

    @Override
    public FTXRenderCarrier getCurCarrier() {
        return mRenderCarrier;
    }

    protected abstract TXVodPlayer getVodPlayer();

    public abstract void handleTRTCObj(FTXRenderCarrier carrier);
}
