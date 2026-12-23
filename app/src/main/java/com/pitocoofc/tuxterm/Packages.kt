package com.pitocoofc.tuxterm

/** A group of essential packages that can be installed with one tap. */
data class EssentialPackage(
    val id: String,
    val name: String,
    val description: String,
    val apt: List<String>,
    val apk: List<String>,
    val aptSizeMb: Int,
    val apkSizeMb: Int,
    val requires: List<String> = emptyList()
)

object PackageCatalog {

    val essentials: List<EssentialPackage> = listOf(
        EssentialPackage(
            id = "nano",
            name = "nano",
            description = "Editor de texto simples no terminal",
            apt = listOf("nano"),
            apk = listOf("nano"),
            aptSizeMb = 1,
            apkSizeMb = 1
        ),
        EssentialPackage(
            id = "git",
            name = "git",
            description = "Controle de versão e download de repositórios",
            apt = listOf("git"),
            apk = listOf("git"),
            aptSizeMb = 14,
            apkSizeMb = 9
        ),
        EssentialPackage(
            id = "download",
            name = "curl + wget",
            description = "Baixar arquivos e testar sites pela internet",
            apt = listOf("curl", "wget"),
            apk = listOf("curl", "wget"),
            aptSizeMb = 2,
            apkSizeMb = 2
        ),
        EssentialPackage(
            id = "python",
            name = "Python 3",
            description = "Linguagem Python com módulo venv",
            apt = listOf("python3", "python3-venv"),
            apk = listOf("python3"),
            aptSizeMb = 18,
            apkSizeMb = 12
        ),
        EssentialPackage(
            id = "pip",
            name = "pip",
            description = "Instalador de bibliotecas Python (chama o Python 3)",
            apt = listOf("python3-pip"),
            apk = listOf("py3-pip"),
            aptSizeMb = 12,
            apkSizeMb = 4,
            requires = listOf("python")
        ),
        EssentialPackage(
            id = "node",
            name = "Node.js + npm",
            description = "JavaScript fora do navegador e gerenciador npm",
            apt = listOf("nodejs", "npm"),
            apk = listOf("nodejs", "npm"),
            aptSizeMb = 38,
            apkSizeMb = 16
        ),
        EssentialPackage(
            id = "build",
            name = "Compilador C/C++",
            description = "gcc, g++, make (build-essential / build-base)",
            apt = listOf("build-essential"),
            apk = listOf("build-base"),
            aptSizeMb = 80,
            apkSizeMb = 30
        ),
        EssentialPackage(
            id = "ssh",
            name = "Cliente SSH",
            description = "ssh, scp e sftp para conectar em outros computadores",
            apt = listOf("openssh-client"),
            apk = listOf("openssh-client"),
            aptSizeMb = 3,
            apkSizeMb = 2
        ),
        EssentialPackage(
            id = "zip",
            name = "unzip + zip",
            description = "Compactar e extrair arquivos .zip",
            apt = listOf("unzip", "zip"),
            apk = listOf("unzip", "zip"),
            aptSizeMb = 2,
            apkSizeMb = 2
        )
    )

    fun byId(id: String): EssentialPackage? = essentials.firstOrNull { it.id == id }

    /** Approximate download size in MB for the given distribution. */
    fun sizeMb(d: Distro, p: EssentialPackage): Int =
        if (d.family == "alpine") p.apkSizeMb else p.aptSizeMb

    fun packageNames(d: Distro, p: EssentialPackage): List<String> =
        if (d.family == "alpine") p.apk else p.apt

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
        val names = resolveIds(ids).flatMap { packageNames(d, it) }.distinct()
        if (names.isEmpty()) return null
        val list = names.joinToString(" ")
        return if (d.family == "alpine") {
            "apk update && apk add --no-cache $list"
        } else {
            "export DEBIAN_FRONTEND=noninteractive; export APT_LISTCHANGES_FRONTEND=none; " +
                "apt-get update -o APT::Sandbox::User=root && " +
                "apt-get install -y --no-install-recommends -o APT::Sandbox::User=root $list"
        }
    }
}
