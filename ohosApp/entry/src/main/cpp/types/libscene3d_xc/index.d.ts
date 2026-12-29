export const ensureHost: (id: string) => boolean;
export const setContentId: (id: string, contentId: string) => void;
export const setPlaying: (id: string, playing: boolean) => void;
export const setCallbacks: (
  id: string,
  onReady?: (payload: object) => void,
  onError?: (payload: object) => void,
  onPerf?: (payload: object) => void
) => void;
export const destroyHost: (id: string) => void;
