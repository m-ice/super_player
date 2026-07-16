// Copyright (c) 2022 Tencent. All rights reserved.

package com.tencent.vod.flutter.player.render;

import com.tencent.vod.flutter.ui.render.FTXRenderCarrier;
import com.tencent.vod.flutter.ui.render.FTXRenderView;

public interface FTXPlayerRenderHost {

    void setUpPlayerView(FTXRenderView renderView);

    /** Detaches only when viewId is still this player's current render target. */
    void detachRenderView(int viewId);

    void setRenderView(FTXRenderCarrier textureView);

}
