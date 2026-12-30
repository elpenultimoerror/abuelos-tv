import SwiftUI
import AppKit

// MARK: - Qué se toca en la tele

enum TV {
    static let launcher = "es.abuelostv.launcher"
    static let port = "5555"
    /// Lista de lo desactivado, guardada en la propia tele para que «Deshacer» sepa qué reactivar.
    static let record = "/data/local/tmp/abuelostv-desactivadas.txt"

    /// Lo que les sobra. Solo se desactiva (no se borra) y solo si está instalado y activo.
    static let unneeded = [
        "com.google.android.apps.tv.launcherx",      // pantalla de inicio de Google TV
        "com.google.android.tungsten.setupwraith",   // necesario para que Inicio no vuelva a Google TV
        "com.google.android.apps.tv.dreamx",         // salvapantallas con fotos (descarga de red)
        "com.google.android.tvrecommendations",
        "com.google.android.videos",                 // app «Google TV» de películas
        "com.google.android.play.games",
        "com.google.android.youtube.tvmusic",
        "com.google.android.youtube.tvkids",
        "com.google.android.feedback",
        "com.amazon.amazonvideo.livingroom",
        "com.disney.disneyplus",
        "com.spotify.tv.android",
        "com.apple.atve.androidtv.appletv",
        "com.dazn",
    ]
}

// MARK: - ADB

struct ADB {
    let exe: URL
    let serial: String

    @discardableResult
    func run(_ args: [String], global: Bool = false) -> (ok: Bool, out: String) {
        let p = Process()
        p.executableURL = exe
        p.arguments = global ? args : ["-s", serial] + args
        let pipe = Pipe()
        p.standardOutput = pipe
        p.standardError = pipe
        do { try p.run() } catch { return (false, error.localizedDescription) }
        let data = pipe.fileHandleForReading.readDataToEndOfFile()
        p.waitUntilExit()
        return (p.terminationStatus == 0, String(decoding: data, as: UTF8.self)
            .trimmingCharacters(in: .whitespacesAndNewlines))
    }

    @discardableResult
    func shell(_ cmd: String) -> (ok: Bool, out: String) { run(["shell", cmd]) }
}

// MARK: - Lógica

enum LineKind { case info, ok, warn, error }
struct LogLine: Identifiable { let id = UUID(); let text: String; let kind: LineKind }

final class Configurator: ObservableObject {
    @Published var ip: String = UserDefaults.standard.string(forKey: "ip") ?? ""
    @Published var busy = false
    @Published var lines: [LogLine] = [
        LogLine(text: "Escribe la dirección IP de la tele y pulsa Instalar.", kind: .info)
    ]

    private var adbURL: URL? { Bundle.main.url(forResource: "adb", withExtension: nil) }
    private var apkURL: URL? { Bundle.main.url(forResource: "AbuelosTV", withExtension: "apk") }

    func install() { start { adb in self.doInstall(adb) } }
    func undo() { start { adb in self.doUndo(adb) } }

    private func start(_ job: @escaping (ADB) -> Void) {
        let address = ip.trimmingCharacters(in: .whitespaces)
        guard !address.isEmpty else { return log("Falta la dirección IP de la tele.", .warn) }
        guard let exe = adbURL else { return log("No encuentro adb dentro de la app.", .error) }
        UserDefaults.standard.set(address, forKey: "ip")
        busy = true
        lines.removeAll()
        let adb = ADB(exe: exe, serial: address.contains(":") ? address : "\(address):\(TV.port)")
        DispatchQueue.global(qos: .userInitiated).async {
            if self.connect(adb) { job(adb) }
            DispatchQueue.main.async { self.busy = false }
        }
    }

    private func log(_ text: String, _ kind: LineKind = .info) {
        DispatchQueue.main.async { self.lines.append(LogLine(text: text, kind: kind)) }
    }

    private func connect(_ adb: ADB) -> Bool {
        log("Conectando con la tele (\(adb.serial))…")
        let c = adb.run(["connect", adb.serial], global: true)
        if !c.out.contains("connected") {
            log("No responde. ¿Está encendida, en la misma wifi y con la depuración activada?", .error)
            return false
        }
        var warned = false
        for _ in 0..<60 {
            let state = adb.run(["get-state"]).out
            if state == "device" { log("Conectado.", .ok); return true }
            if !warned {
                log("Acepta «Permitir depuración» en la tele (marca «Permitir siempre»).", .warn)
                warned = true
            }
            Thread.sleep(forTimeInterval: 1)
        }
        log("La tele no ha dado permiso a tiempo. Vuelve a intentarlo.", .error)
        return false
    }

    private func doInstall(_ adb: ADB) {
        guard let apk = apkURL else { return log("No encuentro AbuelosTV.apk dentro de la app.", .error) }

        log("Instalando Abuelos TV…")
        let inst = adb.run(["install", "-r", apk.path])
        guard inst.out.contains("Success") else {
            // Sin launcher instalado no se desactiva nada: la tele se queda como estaba.
            return log("No se pudo instalar: \(inst.out)", .error)
        }
        log("Abuelos TV instalado.", .ok)

        adb.shell("appops set \(TV.launcher) SYSTEM_ALERT_WINDOW allow")

        let enabled = Set(adb.shell("pm list packages -e").out
            .split(separator: "\n").map { $0.replacingOccurrences(of: "package:", with: "")
                .trimmingCharacters(in: .whitespaces) })
        var disabled: [String] = []
        for pkg in TV.unneeded where enabled.contains(pkg) {
            if adb.shell("pm disable-user --user 0 \(pkg)").out.contains("disabled") { disabled.append(pkg) }
        }
        let previous = adb.shell("cat \(TV.record) 2>/dev/null").out.split(separator: "\n").map(String.init)
        let all = Array(Set(previous + disabled)).sorted()
        adb.shell("printf '%s\\n' \(all.joined(separator: " ")) > \(TV.record)")
        log(disabled.isEmpty ? "No había nada más que desactivar." : "Desactivadas \(disabled.count) apps que no usan.", .ok)

        for key in ["window_animation_scale", "transition_animation_scale", "animator_duration_scale"] {
            adb.shell("settings put global \(key) 0.5")
        }
        log("Animaciones más rápidas.", .ok)

        adb.shell("cmd package set-home-activity \(TV.launcher)/.MainActivity")
        adb.shell("input keyevent KEYCODE_HOME")
        log("Listo. Pulsa Inicio en el mando para comprobarlo.", .ok)
    }

    private func doUndo(_ adb: ADB) {
        let recorded = adb.shell("cat \(TV.record) 2>/dev/null").out
            .split(separator: "\n").map(String.init).filter { !$0.isEmpty }
        let toEnable = recorded.isEmpty ? TV.unneeded : recorded
        for pkg in toEnable { adb.shell("pm enable \(pkg)") }
        adb.shell("rm -f \(TV.record)")
        log("Apps reactivadas.", .ok)

        for key in ["window_animation_scale", "transition_animation_scale", "animator_duration_scale"] {
            adb.shell("settings put global \(key) 1")
        }
        log("Animaciones de fábrica.", .ok)

        adb.run(["uninstall", TV.launcher])
        adb.shell("input keyevent KEYCODE_HOME")
        log("La tele vuelve a estar como venía de fábrica.", .ok)
    }
}

// MARK: - Interfaz

extension Color {
    static let bgTop = Color(red: 0x1C / 255, green: 0x1F / 255, blue: 0x26 / 255)
    static let bgBottom = Color(red: 0x0E / 255, green: 0x10 / 255, blue: 0x14 / 255)
    static let card = Color.white.opacity(0.06)
    static let accent = Color(red: 1, green: 0xB5 / 255, blue: 0x47 / 255)
    static let ink = Color(red: 0xF5 / 255, green: 0xF1 / 255, blue: 0xEA / 255)
    static let dim = Color(red: 0xA8 / 255, green: 0xA3 / 255, blue: 0x97 / 255)
}

struct BigButton: View {
    let title: String
    let symbol: String
    let primary: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Label(title, systemImage: symbol)
                .font(.system(size: 15, weight: .semibold))
                .frame(maxWidth: .infinity, minHeight: 44)
                .foregroundColor(primary ? .bgBottom : .ink)
                .background(RoundedRectangle(cornerRadius: 12).fill(primary ? Color.accent : Color.card))
                .overlay(RoundedRectangle(cornerRadius: 12).stroke(Color.white.opacity(primary ? 0 : 0.12)))
        }
        .buttonStyle(.plain)
    }
}

struct ContentView: View {
    @StateObject private var model = Configurator()
    private let visibleLines = 7

    var body: some View {
        VStack(alignment: .leading, spacing: 18) {
            HStack(spacing: 14) {
                ZStack {
                    Image(systemName: "tv").font(.system(size: 34, weight: .medium)).foregroundColor(.ink)
                    Image(systemName: "heart.fill").font(.system(size: 12)).foregroundColor(.accent).offset(y: -2)
                }
                VStack(alignment: .leading, spacing: 2) {
                    (Text("Abuelos ").foregroundColor(.ink) + Text("TV").foregroundColor(.accent))
                        .font(.system(size: 26, weight: .bold))
                    Text("Configurador de la tele").font(.system(size: 13)).foregroundColor(.dim)
                }
            }

            VStack(alignment: .leading, spacing: 8) {
                Text("DIRECCIÓN DE LA TELE").font(.system(size: 11, weight: .semibold)).foregroundColor(.dim)
                TextField("192.168.1.50", text: $model.ip)
                    .textFieldStyle(.plain)
                    .font(.system(size: 18, weight: .medium, design: .monospaced))
                    .foregroundColor(.ink)
                    .padding(.horizontal, 14).frame(height: 44)
                    .background(RoundedRectangle(cornerRadius: 12).fill(Color.card))
                    .disabled(model.busy)
                Text("En la tele: Ajustes › Red e Internet › pulsa en tu wifi.")
                    .font(.system(size: 11)).foregroundColor(.dim)
            }

            HStack(spacing: 12) {
                BigButton(title: "Instalar Abuelos TV", symbol: "sparkles", primary: true) { model.install() }
                BigButton(title: "Deshacer todo", symbol: "arrow.uturn.backward", primary: false) { model.undo() }
            }
            .disabled(model.busy)
            .opacity(model.busy ? 0.5 : 1)

            VStack(alignment: .leading, spacing: 7) {
                ForEach(model.lines.suffix(visibleLines)) { line in
                    HStack(alignment: .firstTextBaseline, spacing: 8) {
                        Circle().fill(color(line.kind)).frame(width: 7, height: 7)
                        Text(line.text).font(.system(size: 12.5)).foregroundColor(.ink)
                            .lineLimit(2).fixedSize(horizontal: false, vertical: true)
                    }
                }
                Spacer(minLength: 0)
                if model.busy {
                    HStack(spacing: 8) {
                        ProgressView().controlSize(.small)
                        Text("Trabajando…").font(.system(size: 12)).foregroundColor(.dim)
                    }
                }
            }
            .padding(14)
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
            .background(RoundedRectangle(cornerRadius: 12).fill(Color.black.opacity(0.25)))
        }
        .padding(26)
        .frame(width: 560, height: 520)
        .background(LinearGradient(colors: [.bgTop, .bgBottom], startPoint: .top, endPoint: .bottom))
        .preferredColorScheme(.dark)
    }

    private func color(_ k: LineKind) -> Color {
        switch k {
        case .info: return .dim
        case .ok: return .green
        case .warn: return .accent
        case .error: return .red
        }
    }
}

@main
struct AbuelosTVApp: App {
    var body: some Scene {
        WindowGroup("Abuelos TV") { ContentView() }
            .windowResizability(.contentSize)
            .windowStyle(.hiddenTitleBar)
    }
}
