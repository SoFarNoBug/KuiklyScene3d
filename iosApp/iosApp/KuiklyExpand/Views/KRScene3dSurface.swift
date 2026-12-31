import Metal
import OpenKuiklyIOSRender
import scene3dDemo
import UIKit

/**
 * iOS KR Present: CAMetalLayer + CADisplayLink → Scene3dWgpuIosBridge (EngineSurfaces + FramePump).
 */
@objc(KRScene3dSurface)
public final class KRScene3dSurface: KRView {
    private let metalHost = MetalHostView(frame: .zero)
    private var contentId: String = ""
    private var playing: Bool = true
    private var gesturesEnabled: Bool = true
    private var readyFired = false
    private var sessionHandle: Int64 = 0
    private var lastW: Int32 = 0
    private var lastH: Int32 = 0
    private var lastFrameTs: CFTimeInterval = 0
    private var displayLink: CADisplayLink?
    private var displayLinkProxy: DisplayLinkProxy?
    private var tickLogRemaining: Int = 3
    private var renderFailLogged = false

    @objc public var css_onReady: KuiklyRenderCallback?
    @objc public var css_onError: KuiklyRenderCallback?
    @objc public var css_onPerf: KuiklyRenderCallback? {
        didSet { syncPerfListening() }
    }
    @objc public var css_onPick: KuiklyRenderCallback?

    public override init(frame: CGRect) {
        super.init(frame: frame)
        backgroundColor = UIColor(red: 0.05, green: 0.07, blue: 0.09, alpha: 1)
        isOpaque = true
        metalHost.translatesAutoresizingMaskIntoConstraints = false
        addSubview(metalHost)
        NSLayoutConstraint.activate([
            metalHost.leadingAnchor.constraint(equalTo: leadingAnchor),
            metalHost.trailingAnchor.constraint(equalTo: trailingAnchor),
            metalHost.topAnchor.constraint(equalTo: topAnchor),
            metalHost.bottomAnchor.constraint(equalTo: bottomAnchor),
        ])
        installGestures()
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) {
        fatalError("init(coder:) has not been implemented")
    }

    deinit {
        teardownSession()
    }

    /// 显式 setter（避免 Swift property 对 Kuikly 宏派发不兼容）。
    @objc public func setCss_contentId(_ value: NSString?) {
        let next = (value as String?) ?? ""
        if next == contentId { return }
        if !contentId.isEmpty {
            Scene3dWgpuIosBridge.shared.invalidateOrbit(contentId: contentId)
        }
        contentId = next
        NSLog("[KRScene3dSurface] setCss_contentId=%@", next)
    }

    @objc public func setCss_playing(_ value: NSNumber?) {
        playing = value?.boolValue ?? true
        if playing {
            ensureDisplayLink()
        } else {
            lastFrameTs = 0
        }
    }

    @objc public func setCss_gesturesEnabled(_ value: NSNumber?) {
        gesturesEnabled = value?.boolValue ?? true
    }

    private func installGestures() {
        metalHost.isUserInteractionEnabled = true
        let orbitPan = UIPanGestureRecognizer(target: self, action: #selector(onOrbitPan(_:)))
        orbitPan.maximumNumberOfTouches = 1
        metalHost.addGestureRecognizer(orbitPan)
        let translatePan = UIPanGestureRecognizer(target: self, action: #selector(onTranslatePan(_:)))
        translatePan.minimumNumberOfTouches = 2
        translatePan.maximumNumberOfTouches = 2
        metalHost.addGestureRecognizer(translatePan)
        let pinch = UIPinchGestureRecognizer(target: self, action: #selector(onPinch(_:)))
        metalHost.addGestureRecognizer(pinch)
        let tap = UITapGestureRecognizer(target: self, action: #selector(onTapPick(_:)))
        tap.numberOfTapsRequired = 1
        tap.numberOfTouchesRequired = 1
        tap.require(toFail: orbitPan)
        metalHost.addGestureRecognizer(tap)
    }

    @objc private func onTapPick(_ gesture: UITapGestureRecognizer) {
        guard css_onPick != nil, sessionHandle != 0, !contentId.isEmpty else { return }
        let loc = gesture.location(in: metalHost)
        let scale = metalHost.contentScaleFactor
        // Engine.pick 使用 Surface 像素坐标（drawable）
        let px = Float(loc.x * scale)
        let py = Float(loc.y * scale)
        guard let hit = Scene3dWgpuIosBridge.shared.pick(
            handle: sessionHandle,
            contentId: contentId,
            viewportX: px,
            viewportY: py
        ) else { return }
        css_onPick?([
            "nodeName": hit.nodeName,
            "distance": hit.distance,
            "x": hit.x,
            "y": hit.y,
            "z": hit.z,
        ] as NSDictionary)
    }

    @objc private func onOrbitPan(_ gesture: UIPanGestureRecognizer) {
        guard gesturesEnabled, !contentId.isEmpty else { return }
        let t = gesture.translation(in: metalHost)
        Scene3dWgpuIosBridge.shared.orbitByPixels(
            contentId: contentId,
            dxPx: Float(t.x),
            dyPx: Float(t.y)
        )
        gesture.setTranslation(.zero, in: metalHost)
    }

    @objc private func onTranslatePan(_ gesture: UIPanGestureRecognizer) {
        guard gesturesEnabled, !contentId.isEmpty else { return }
        let t = gesture.translation(in: metalHost)
        Scene3dWgpuIosBridge.shared.panByPixels(
            contentId: contentId,
            dxPx: Float(t.x),
            dyPx: Float(t.y)
        )
        gesture.setTranslation(.zero, in: metalHost)
    }

    @objc private func onPinch(_ gesture: UIPinchGestureRecognizer) {
        guard gesturesEnabled, !contentId.isEmpty else { return }
        let scale = Float(gesture.scale)
        guard scale > 0.01 else { return }
        // 对齐 Android zoom(1/sf)
        Scene3dWgpuIosBridge.shared.zoomByFactor(contentId: contentId, factor: 1.0 / scale)
        gesture.scale = 1
    }

    public override func didMoveToWindow() {
        super.didMoveToWindow()
        if window != nil {
            // didMoveToWindow 常早于 layout / Compose 属性；有尺寸再 create。
            tryEnsureSession()
            ensureDisplayLink()
        } else {
            teardownSession()
        }
    }

    public override func layoutSubviews() {
        super.layoutSubviews()
        metalHost.frame = bounds
        metalHost.updateDrawableSize()
        tryEnsureSession()
        resizeSessionIfNeeded()
    }

    @objc fileprivate func onDisplayTick(_ link: CADisplayLink) {
        guard playing, sessionHandle != 0, !contentId.isEmpty else {
            if tickLogRemaining > 0 {
                tickLogRemaining -= 1
                NSLog(
                    "[KRScene3dSurface] tick skip playing=%d handle=%lld contentId=%@",
                    playing ? 1 : 0,
                    sessionHandle,
                    contentId
                )
            }
            return
        }
        let now = link.timestamp
        let dt: Float
        if lastFrameTs == 0 {
            dt = 1.0 / 60.0
        } else {
            dt = Float(min(max(now - lastFrameTs, 0), 0.1))
        }
        lastFrameTs = now
        let ok = Scene3dWgpuIosBridge.shared.tick(
            handle: sessionHandle,
            contentId: contentId,
            dtSecs: dt
        )
        if tickLogRemaining > 0 {
            tickLogRemaining -= 1
            NSLog("[KRScene3dSurface] tick ok=%d dt=%.4f", ok ? 1 : 0, dt)
        }
        if !ok {
            let detail = Scene3dWgpuIosBridge.shared.lastTickError()
            if !renderFailLogged {
                renderFailLogged = true
                NSLog("[KRScene3dSurface] RENDER_FAILED: %@", detail)
            }
            fireError(
                code: "RENDER_FAILED",
                message: detail.isEmpty ? "Scene3dWgpuIosBridge.tick failed" : detail
            )
        }
        pollPerfIfNeeded()
    }

    private func tryEnsureSession() {
        guard window != nil, sessionHandle == 0 else { return }
        metalHost.updateDrawableSize()
        let size = metalHost.metalLayer.drawableSize
        // 等 layout 出有效像素，避免 1x1 建 Session。
        guard size.width >= 2, size.height >= 2 else { return }
        ensureSession()
    }

    private func ensureSession() {
        guard sessionHandle == 0 else { return }
        metalHost.updateDrawableSize()
        if metalHost.metalLayer.device == nil {
            let msg = "CAMetalLayer.device is nil (MTLCreateSystemDefaultDevice failed)"
            NSLog("[KRScene3dSurface] CREATE_FAILED: %@", msg)
            fireError(code: "CREATE_FAILED", message: msg)
            fireReadyOnce(backend: "wgpu-blocked")
            return
        }
        let size = metalHost.metalLayer.drawableSize
        let w = Int32(max(1, size.width.rounded()))
        let h = Int32(max(1, size.height.rounded()))
        let layerPtr = Int64(bitPattern: UInt64(UInt(bitPattern: Unmanaged.passUnretained(metalHost.metalLayer).toOpaque())))
        let handle = Scene3dWgpuIosBridge.shared.create(
            metalLayerPtr: layerPtr,
            width: w,
            height: h
        )
        if handle == 0 {
            let detail = Scene3dWgpuIosBridge.shared.lastCreateError()
            let msg = detail.isEmpty ? "IosSurfaces.create failed" : detail
            NSLog("[KRScene3dSurface] CREATE_FAILED: %@", msg)
            fireError(code: "CREATE_FAILED", message: msg)
            fireReadyOnce(backend: "wgpu-blocked")
            return
        }
        sessionHandle = handle
        lastW = w
        lastH = h
        syncPerfListening()
        let backend = Scene3dWgpuIosBridge.shared.backendId(handle: handle)
        NSLog("[KRScene3dSurface] onReady backend=%@ size=%dx%d contentId=%@", backend, w, h, contentId)
        fireReadyOnce(backend: backend)
    }

    private func resizeSessionIfNeeded() {
        guard sessionHandle != 0 else { return }
        let size = metalHost.metalLayer.drawableSize
        let w = Int32(max(1, size.width.rounded()))
        let h = Int32(max(1, size.height.rounded()))
        if w == lastW && h == lastH { return }
        lastW = w
        lastH = h
        Scene3dWgpuIosBridge.shared.resize(handle: sessionHandle, width: w, height: h)
    }

    private func ensureDisplayLink() {
        guard displayLink == nil else { return }
        let proxy = DisplayLinkProxy()
        proxy.owner = self
        displayLinkProxy = proxy
        let link = CADisplayLink(target: proxy, selector: #selector(DisplayLinkProxy.tick(_:)))
        link.add(to: .main, forMode: .common)
        displayLink = link
    }

    private func teardownSession() {
        displayLink?.invalidate()
        displayLink = nil
        displayLinkProxy = nil
        lastFrameTs = 0
        if sessionHandle != 0 {
            Scene3dWgpuIosBridge.shared.destroy(handle: sessionHandle)
            sessionHandle = 0
        }
        if !contentId.isEmpty {
            Scene3dWgpuIosBridge.shared.unregisterContent(contentId: contentId)
        }
        readyFired = false
    }

    private func fireReadyOnce(backend: String) {
        guard !readyFired else { return }
        readyFired = true
        css_onReady?(["backend": backend] as NSDictionary)
    }

    private func fireError(code: String, message: String) {
        css_onError?(["code": code, "message": message] as NSDictionary)
    }

    private func syncPerfListening() {
        guard sessionHandle != 0 else { return }
        Scene3dWgpuIosBridge.shared.setPerfEnabled(
            handle: sessionHandle,
            enabled: css_onPerf != nil
        )
    }

    private func pollPerfIfNeeded() {
        guard css_onPerf != nil, sessionHandle != 0 else { return }
        guard let sample = Scene3dWgpuIosBridge.shared.takePerfSample(handle: sessionHandle) else { return }
        css_onPerf?([
            "fps": sample.fps,
            "frameMs": sample.frameMs,
            "drawCalls": Int(sample.drawCalls),
            "triangleApprox": Int(sample.triangleApprox),
        ] as NSDictionary)
    }
}

private final class DisplayLinkProxy: NSObject {
    weak var owner: KRScene3dSurface?

    @objc func tick(_ link: CADisplayLink) {
        owner?.onDisplayTick(link)
    }
}

private final class MetalHostView: UIView {
    override class var layerClass: AnyClass { CAMetalLayer.self }

    var metalLayer: CAMetalLayer { layer as! CAMetalLayer }

    override init(frame: CGRect) {
        super.init(frame: frame)
        isOpaque = true
        contentScaleFactor = UIScreen.main.nativeScale
        // wgpu CoreAnimationLayer 要求 layer.device 非空；缺省 device 会导致 create_metal 失败。
        if let device = MTLCreateSystemDefaultDevice() {
            metalLayer.device = device
        }
        metalLayer.pixelFormat = .bgra8Unorm
        metalLayer.framebufferOnly = true
        metalLayer.contentsScale = contentScaleFactor
        backgroundColor = .black
        updateDrawableSize()
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) {
        fatalError("init(coder:) has not been implemented")
    }

    override func didMoveToWindow() {
        super.didMoveToWindow()
        if let window {
            contentScaleFactor = window.screen.nativeScale
            metalLayer.contentsScale = contentScaleFactor
            updateDrawableSize()
        }
    }

    func updateDrawableSize() {
        let scale = contentScaleFactor > 0 ? contentScaleFactor : UIScreen.main.nativeScale
        let next = CGSize(
            width: max(1, floor(bounds.width * scale)),
            height: max(1, floor(bounds.height * scale))
        )
        if metalLayer.drawableSize != next {
            metalLayer.drawableSize = next
        }
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        updateDrawableSize()
    }
}
