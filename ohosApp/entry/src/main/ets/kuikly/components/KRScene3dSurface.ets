/**
 * Ohos KR island scaffold for KRScene3dSurface.
 * XComponent surface → OhosSurfaces.create pump lands with native .so; props/events match Android.
 */
import { KRAny, KuiklyRenderBaseView, KuiklyRenderCallback } from '@kuikly-open/render';
import { ComponentContent } from '@kit.ArkUI';

const PROP_CONTENT_ID = 'contentId';
const PROP_PLAYING = 'playing';
const PROP_ON_READY = 'onReady';
const PROP_ON_ERROR = 'onError';

@Observed
export class KRScene3dSurface extends KuiklyRenderBaseView {
  static readonly VIEW_NAME = 'KRScene3dSurface';

  xcId: string = '';
  cssContentId: string = '';
  cssPlaying: boolean = true;
  cssOnReady: KuiklyRenderCallback | null = null;
  cssOnError: KuiklyRenderCallback | null = null;
  private readyFired: boolean = false;

  constructor() {
    super();
    this.xcId = `scene3d_xc_${Date.now()}`;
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
        return true;
      case PROP_PLAYING:
        this.cssPlaying = propValue === true || propValue === 1 || propValue === 'true';
        return true;
      case PROP_ON_READY:
        this.cssOnReady = propValue as KuiklyRenderCallback;
        return true;
      case PROP_ON_ERROR:
        this.cssOnError = propValue as KuiklyRenderCallback;
        return true;
      default:
        return super.setProp(propKey, propValue);
    }
  }

  call(method: string, params: KRAny, callback: KuiklyRenderCallback | null): KRAny {
    return null;
  }

  onSurfaceLoad(): void {
    if (!this.readyFired) {
      this.readyFired = true;
      if (this.cssOnReady) {
        this.cssOnReady({ backend: 'ohos-stub' } as KRAny);
      }
    }
    if (this.cssOnError) {
      this.cssOnError({
        code: 'OHOS_BRIDGE_PENDING',
        message: 'KRScene3dSurface XComponent registered; OhosSurfaces pump not wired yet'
      } as KRAny);
    }
  }
}

@Component
export struct KRScene3dSurfaceArk {
  @ObjectLink renderView: KRScene3dSurface

  build() {
    Stack() {
      XComponent({
        id: this.renderView.xcId,
        type: XComponentType.SURFACE
      })
        .width('100%')
        .height('100%')
        .onLoad(() => {
          this.renderView.onSurfaceLoad();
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
