package com.jlj.kuiklyscene3d

/**
 * iOS KR registration hook.
 * Host [KRScene3dSurface] Swift UIView registers the same [VIEW_NAME];
 * Metal → IosSurfaces.create pump wires in a follow-up.
 */
object KRScene3dSurfaceIos {
    const val VIEW_NAME: String = Scene3dSurfaceView.VIEW_NAME
}
