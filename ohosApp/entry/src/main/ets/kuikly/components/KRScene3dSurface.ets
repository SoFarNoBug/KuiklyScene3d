/**
 * KRScene3dSurface — Ohos XComponent + libscene3d_xc → OhosSurfaces Present.
 */
import { KRAny, KuiklyRenderBaseView, KuiklyRenderCallback } from '@kuikly-open/render';
import { ComponentContent } from '@kit.ArkUI';
import scene3dXc from 'libscene3d_xc.so';

const PROP_CONTENT_ID = 'contentId';
const PROP_PLAYING = 'playing';
const PROP_GESTURES = 'gesturesEnabled';
const PROP_ON_READY = 'onReady';
const PROP_ON_ERROR = 'onError';
const PROP_ON_PERF = 'onPerf';
const PROP_ON_PICK = 'onPick';

let gScene3dXcSeq = 0;

@Observed
export class KRScene3dSurface extends KuiklyRenderBaseView {
  static readonly VIEW_NAME = 'KRScene3dSurface';

  xcId: string = '';
  cssContentId: string = '';
  cssPlaying: boolean = true;
  cssGesturesEnabled: boolean = true;
  cssOnReady: KuiklyRenderCallback | null = null;
  cssOnError: KuiklyRenderCallback | null = null;
  cssOnPerf: KuiklyRenderCallback | null = null;
  cssOnPick: KuiklyRenderCallback | null = null;
  private nativeBound: boolean = false;

  constructor() {
    super();
    gScene3dXcSeq += 1;
    this.xcId = `scene3d_xc_${gScene3dXcSeq}`;
  }

  createArkUIView(): ComponentContent<KuiklyRenderBaseView> {
    const uiContext = this.getUIContext() as UIContext;
    return new ComponentContent<KuiklyRenderBaseView>(
      uiContext,
      wrapBuilder<[KuiklyRenderBaseView]>(createScene3dSurfaceView),
      this
    );
  }

  setProp(propKey: string, propValue: KRAny | KuiklyRenderCallback): boolean {
    switch (propKey) {
      case PROP_CONTENT_ID:
        this.cssContentId = (propValue as string) ?? '';
        this.pushContentId();
        return true;
      case PROP_PLAYING:
        this.cssPlaying = propValue === true || propValue === 1 || propValue === 'true';
        this.pushPlaying();
        return true;
      case PROP_GESTURES:
        this.cssGesturesEnabled =
          propValue === true || propValue === 1 || propValue === 'true' || propValue === '1';
        this.pushGestures();
        return true;
      case PROP_ON_READY:
        this.cssOnReady = propValue as KuiklyRenderCallback;
        this.pushCallbacks();
        return true;
      case PROP_ON_ERROR:
        this.cssOnError = propValue as KuiklyRenderCallback;
        this.pushCallbacks();
        return true;
      case PROP_ON_PERF:
        this.cssOnPerf = propValue as KuiklyRenderCallback;
        this.pushCallbacks();
        return true;
      case PROP_ON_PICK:
        this.cssOnPick = propValue as KuiklyRenderCallback;
        this.pushCallbacks();
        return true;
      default:
        return super.setProp(propKey, propValue);
    }
  }

  call(method: string, params: KRAny, callback: KuiklyRenderCallback | null): KRAny {
    return null;
  }

  bindNative(): void {
    if (this.nativeBound) {
      return;
    }
    try {
      scene3dXc.ensureHost(this.xcId);
      this.pushCallbacks();
      this.pushContentId();
      this.pushPlaying();
      this.pushGestures();
      this.nativeBound = true;
    } catch (e) {
      this.fireLocalError('BLOCKED', `libscene3d_xc unavailable: ${String(e)}`);
    }
  }

  unbindNative(): void {
    if (!this.nativeBound) {
      return;
    }
    // Ark @ObjectLink 重建会走 aboutToDisappear：
    // - 勿 destroyHost（拆 GPU session 且未必再 OnSurfaceCreated → 永久黑屏）
    // - 勿 setPlaying(false)（重建后可能不再 aboutToAppear → 泵永久停）
    // GPU 生命周期交给 XComponent OnSurfaceDestroyed。
    this.nativeBound = false;
  }

  private pushContentId(): void {
    try {
      scene3dXc.setContentId(this.xcId, this.cssContentId);
    } catch (_e) {
      // so 未就绪时由 bindNative 再推
    }
  }

  private pushPlaying(): void {
    try {
      scene3dXc.setPlaying(this.xcId, this.cssPlaying);
    } catch (_e) {
      // ignore
    }
  }

  private pushGestures(): void {
    try {
      scene3dXc.setGesturesEnabled(this.xcId, this.cssGesturesEnabled);
    } catch (_e) {
      // ignore
    }
  }

  private pushCallbacks(): void {
    try {
      const self = this;
      scene3dXc.setCallbacks(
        this.xcId,
        (payload: object) => {
          if (self.cssOnReady) {
            self.cssOnReady(payload as KRAny);
          }
        },
        (payload: object) => {
          if (self.cssOnError) {
            self.cssOnError(payload as KRAny);
          }
        },
        (payload: object) => {
          if (self.cssOnPerf) {
            self.cssOnPerf(payload as KRAny);
          }
        },
        (payload: object) => {
          if (self.cssOnPick) {
            self.cssOnPick(payload as KRAny);
          }
        }
      );
    } catch (_e) {
      // ignore
    }
  }

  private fireLocalError(code: string, message: string): void {
    if (this.cssOnError) {
      this.cssOnError({ code: code, message: message } as KRAny);
    }
  }
}

@Component
export struct KRScene3dSurfaceArk {
  @ObjectLink renderView: KRScene3dSurface

  aboutToAppear(): void {
    this.renderView.bindNative();
  }

  aboutToDisappear(): void {
    this.renderView.unbindNative();
  }

  build() {
    Stack() {
      XComponent({
        id: this.renderView.xcId,
        type: XComponentType.SURFACE,
        libraryname: 'scene3d_xc'
      })
        .width('100%')
        .height('100%')
        .onLoad(() => {
          this.renderView.bindNative();
        })
    }
    .width('100%')
    .height('100%')
    .backgroundColor('#0D1117')
  }
}

@Builder
function createScene3dSurfaceView(view: KuiklyRenderBaseView) {
  KRScene3dSurfaceArk({ renderView: view as KRScene3dSurface })
}
