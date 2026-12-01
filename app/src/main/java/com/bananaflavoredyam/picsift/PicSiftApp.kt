package com.bananaflavoredyam.picsift

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.VideoFrameDecoder

class PicSiftApp : Application(), ImageLoaderFactory {
    // 동영상도 썸네일이 보이도록 이미지 로더에 동영상 프레임 디코더를 추가해요.
    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this)
            .components { add(VideoFrameDecoder.Factory()) }
            .crossfade(true)
            .build()
}
