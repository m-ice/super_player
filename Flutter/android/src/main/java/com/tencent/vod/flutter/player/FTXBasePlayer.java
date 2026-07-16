// Copyright (c) 2022 Tencent. All rights reserved.

package com.tencent.vod.flutter.player;

import com.tencent.liteav.base.util.LiteavLog;
import com.tencent.vod.flutter.ui.render.FTXRenderView;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * player base
 */
public abstract class FTXBasePlayer {
    private static final AtomicInteger mAtomicId = new AtomicInteger(0);
    private final int mPlayerId;
    private final AtomicBoolean mDestroyed = new AtomicBoolean(false);
    // The PlatformView can be recreated while the player remains alive. Keep the
    // association so an old view cannot detach a newer view during dispose().
    private int mAttachedViewId = -1;

    public int getPlayerId() {
        return mPlayerId;
    }

    public FTXBasePlayer() {
        mPlayerId = mAtomicId.incrementAndGet();
    }

    public boolean isDestroyed() {
        return mDestroyed.get();
    }

    public synchronized void attachRenderView(int viewId) {
        mAttachedViewId = viewId;
    }

    public synchronized boolean isAttachedToRenderView(int viewId) {
        return mAttachedViewId == viewId;
    }

    public synchronized boolean clearAttachedRenderView(int viewId) {
        if (mAttachedViewId != viewId) {
            return false;
        }
        mAttachedViewId = -1;
        return true;
    }

    public synchronized int getAttachedViewId() {
        return mAttachedViewId;
    }

    protected boolean markDestroyedIfNeeded() {
        return mDestroyed.compareAndSet(false, true);
    }

    public void destroy() {

    }

}
