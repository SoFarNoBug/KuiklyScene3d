import SwiftUI
import scene3dDemo

struct ContentView: View {

    var body: some View {
        KuiklyRenderViewPage(pageName: "home", data: [:]).ignoresSafeArea()
    }
}

struct ContentView_Previews: PreviewProvider {
    static var previews: some View {
        ContentView()
    }
}
