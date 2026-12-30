import { KuiklyNativeManager } from '@kuikly-open/render';
import Napi from 'libentry.so';
import { ResfileHolder } from './ResfileHolder';

class MyNativeManager extends KuiklyNativeManager {
  protected loadNative(): number {
    if (ResfileHolder.dir.length > 0 && typeof Napi.setDemoResfileDir === 'function') {
      Napi.setDemoResfileDir(ResfileHolder.dir);
    }
    return Napi.initKuikly();
  }
}

const globalNativeManager = new MyNativeManager();

export default globalNativeManager;
