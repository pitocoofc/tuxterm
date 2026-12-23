package com.pitocoofc.tuxterm

/** A package (or group) that can be installed with one tap inside a distro. */
data class EssentialPackage(
    val id: String,
    val name: String,
    val description: String,
    val apt: List<String>,
    val apk: List<String>,
    val aptSizeMb: Int,
    val apkSizeMb: Int,
    val requires: List<String> = emptyList(),
    /** Void Linux (xbps) package names and size. */
    val xbps: List<String> = emptyList(),
    val xbpsSizeMb: Int = 0,
    /** Distro ids where this package is shown. Null means every distro. */
    val distros: List<String>? = null,
    /** Section title shown on the package screen. */
    val category: String = "Pacotes essenciais"
)

object PackageCatalog {

    private const val TOOLS = "Ferramentas Kali (segurança)"

    val essentials: List<EssentialPackage> = listOf(
        EssentialPackage(
            id = "nano",
            name = "nano",
            description = "Editor de texto simples no terminal",
            apt = listOf("nano"),
            apk = listOf("nano"),
            aptSizeMb = 1,
            apkSizeMb = 1,
            xbps = listOf("nano"),
            xbpsSizeMb = 1
        ),
        EssentialPackage(
            id = "git",
            name = "git",
            description = "Controle de versão e download de repositórios",
            apt = listOf("git"),
            apk = listOf("git"),
            aptSizeMb = 14,
            apkSizeMb = 9,
            xbps = listOf("git"),
            xbpsSizeMb = 12
        ),
        EssentialPackage(
            id = "download",
            name = "curl + wget",
            description = "Baixar arquivos e testar sites pela internet",
            apt = listOf("curl", "wget"),
            apk = listOf("curl", "wget"),
            aptSizeMb = 2,
            apkSizeMb = 2,
            xbps = listOf("curl", "wget"),
            xbpsSizeMb = 2
        ),
        EssentialPackage(
            id = "python",
            name = "Python 3",
            description = "Linguagem Python (inclui venv onde existe)",
            apt = listOf("python3", "python3-venv"),
            apk = listOf("python3"),
            aptSizeMb = 18,
            apkSizeMb = 12,
            xbps = listOf("python3"),
            xbpsSizeMb = 15
        ),
        EssentialPackage(
            id = "pip",
            name = "pip",
            description = "Instalador de bibliotecas Python (chama o Python 3)",
            apt = listOf("python3-pip"),
            apk = listOf("py3-pip"),
            aptSizeMb = 12,
            apkSizeMb = 4,
            requires = listOf("python"),
            xbps = listOf("python3-pip"),
            xbpsSizeMb = 4
        ),
        EssentialPackage(
            id = "node",
            name = "Node.js",
            description = "JavaScript fora do navegador (npm incluído no Debian/Ubuntu/Alpine)",
            apt = listOf("nodejs", "npm"),
            apk = listOf("nodejs", "npm"),
            aptSizeMb = 38,
            apkSizeMb = 16,
            xbps = listOf("nodejs"),
            xbpsSizeMb = 16
        ),
        EssentialPackage(
            id = "build",
            name = "Compilador C/C++",
            description = "gcc, g++, make (build-essential / build-base / base-devel)",
            apt = listOf("build-essential"),
            apk = listOf("build-base"),
            aptSizeMb = 80,
            apkSizeMb = 30,
            xbps = listOf("base-devel"),
            xbpsSizeMb = 25
        ),
        EssentialPackage(
            id = "ssh",
            name = "Cliente SSH",
            description = "ssh, scp e sftp para conectar em outros computadores",
            apt = listOf("openssh-client"),
            apk = listOf("openssh-client"),
            aptSizeMb = 3,
            apkSizeMb = 2,
            xbps = listOf("openssh"),
            xbpsSizeMb = 2
        ),
        EssentialPackage(
            id = "zip",
            name = "unzip + zip",
            description = "Compactar e extrair arquivos .zip",
            apt = listOf("unzip", "zip"),
            apk = listOf("unzip", "zip"),
            aptSizeMb = 2,
            apkSizeMb = 2,
            xbps = listOf("unzip", "zip"),
            xbpsSizeMb = 2
        ),
        EssentialPackage(
            id = "nmap",
            name = "nmap",
            description = "Scanner de portas e redes",
            apt = listOf("nmap"),
            apk = listOf("nmap"),
            aptSizeMb = 3,
            apkSizeMb = 2,
            xbps = listOf("nmap"),
            xbpsSizeMb = 2,
            category = TOOLS
        ),
        EssentialPackage(
            id = "sqlmap",
            name = "sqlmap",
            description = "Teste de injeção SQL em sites",
            apt = listOf("sqlmap"),
            apk = emptyList(),
            aptSizeMb = 4,
            apkSizeMb = 0,
            distros = listOf("ubuntu", "debian", "kali"),
            category = TOOLS
        ),
        EssentialPackage(
            id = "hydra",
            name = "hydra",
            description = "Teste de força bruta em senhas",
            apt = listOf("hydra"),
            apk = emptyList(),
            aptSizeMb = 2,
            apkSizeMb = 0,
            distros = listOf("ubuntu", "debian", "kali"),
            category = TOOLS
        ),
        EssentialPackage(
            id = "nikto",
            name = "nikto",
            description = "Scanner de vulnerabilidades em sites",
            apt = listOf("nikto"),
            apk = emptyList(),
            aptSizeMb = 3,
            apkSizeMb = 0,
            distros = listOf("ubuntu", "debian", "kali"),
            category = TOOLS
        ),
        EssentialPackage(
            id = "tshark",
            name = "tshark (Wireshark CLI)",
            description = "Análise de tráfego de rede",
            apt = listOf("tshark"),
            apk = emptyList(),
            aptSizeMb = 15,
            apkSizeMb = 0,
            distros = listOf("ubuntu", "debian", "kali"),
            category = TOOLS
        ),
        EssentialPackage(
            id = "metasploit",
            name = "Metasploit Framework",
            description = "Plataforma de testes de penetração (download grande)",
            apt = listOf("metasploit-framework"),
            apk = emptyList(),
            aptSizeMb = 350,
            apkSizeMb = 0,
            distros = listOf("kali"),
            category = TOOLS
        ),
        EssentialPackage(
            id = "kali-headless",
            name = "kali-linux-headless",
            description = "Conjunto completo de ferramentas Kali sem área gráfica (muito grande)",
            apt = listOf("kali-linux-headless"),
            apk = emptyList(),
            aptSizeMb = 900,
            apkSizeMb = 0,
            distros = listOf("kali"),
            category = TOOLS
        )
    )

    fun byId(id: String): EssentialPackage? = essentials.firstOrNull { it.id == id }

    /** Approximate download size in MB for the given distribution. */
    fun sizeMb(d: Distro, p: EssentialPackage): Int = when (d.family) {
        "alpine" -> p.apkSizeMb
        "void" -> p.xbpsSizeMb
        else -> p.aptSizeMb
    }

    fun packageNames(d: Distro, p: EssentialPackage): List<String> = when (d.family) {
        "alpine" -> p.apk
        "void" -> p.xbps
        else -> p.apt
    }

    /** True when the package exists for this distro and is allowed on it. */
    fun available(d: Distro, p: EssentialPackage): Boolean =
        (p.distros == null || d.id in p.distros) && packageNames(d, p).isNotEmpty()

    fun availablePackages(d: Distro): List<EssentialPackage> =
        essentials.filter { available(d, it) }

    /** Adds required packages and returns the result in catalog order. */
    fun resolveIds(ids: Set<String>): List<EssentialPackage> {
        val all = LinkedHashSet<String>(ids)
        var changed = true
        while (changed) {
            changed = false
            for (id in all.toList()) {
                val p = byId(id) ?: continue
                for (req in p.requires) {
                    if (all.add(req)) changed = true
                }
            }
        }
        return essentials.filter { it.id in all }
    }

    /** Shell script that installs the chosen packages inside the distro. */
    fun installScript(d: Distro, ids: Set<String>): String? {
        val names = resolveIds(ids)
            .filter { available(d, it) }
            .flatMap { packageNames(d, it) }
            .distinct()
        if (names.isEmpty()) return null
        val list = names.joinToString(" ")
        return when (d.family) {
            "alpine" -> "apk update && apk add --no-cache $list"
            "void" -> "xbps-install -Sy $list"
            else ->
                "export DEBIAN_FRONTEND=noninteractive; export APT_LISTCHANGES_FRONTEND=none; " +
                    "apt-get update -o APT::Sandbox::User=root && " +
                    "apt-get install -y --no-install-recommends -o APT::Sandbox::User=root $list"
        }
    }
}
