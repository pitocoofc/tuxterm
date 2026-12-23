package com.pitocoofc.tuxterm

/** A rootfs archive pinned by URL and SHA-256. */
data class Artifact(val url: String, val sha256: String)

/** A Linux distribution that can be installed into the app's private storage. */
data class Distro(
    val id: String,
    /** Package manager family: "debian" (apt), "alpine" (apk) or "void" (xbps). */
    val family: String,
    val name: String,
    val tag: String,
    val description: String,
    val sizeMb: Int,
    val artifacts: Map<String, Artifact>,
    /** Light distros can use the visual interface in the browser (localhost:8080). */
    val light: Boolean = false
)

object DistroCatalog {
    val all: List<Distro> = listOf(
        Distro(
            id = "ubuntu",
            family = "debian",
            name = "Ubuntu 24.04 LTS",
            tag = "glibc · bash · apt · ~30 MB",
            description = "Base oficial Ubuntu (ubuntu-base). Compatibilidade máxima com programas Linux: " +
                "apt, dpkg, Python, Node, compiladores C/C++ e a maioria dos binários glibc.",
            sizeMb = 30,
            artifacts = mapOf(
                "arm64-v8a" to Artifact(
                    "https://cdimage.ubuntu.com/ubuntu-base/releases/24.04/release/ubuntu-base-24.04.5-base-arm64.tar.gz",
                    "a91d5a93010193712d346d761372b7c9db6dfcf093893161c64ca107f05914f2"
                ),
                "x86_64" to Artifact(
                    "https://cdimage.ubuntu.com/ubuntu-base/releases/24.04/release/ubuntu-base-24.04.5-base-amd64.tar.gz",
                    "e77b6f10c2590cef872b33ee9f635a0e3fd1f57fb074c0e52b5c7f56147a0c86"
                )
            )
        ),
        Distro(
            id = "debian",
            family = "debian",
            name = "Debian 12 (Bookworm)",
            tag = "glibc · bash · apt · ~28 MB · leve",
            description = "Imagem slim oficial do Debian (debuerreotype). Também usa glibc e apt. " +
                "Boa escolha para servidores, scripts e pacotes estáveis.",
            sizeMb = 28,
            light = true,
            artifacts = mapOf(
                "arm64-v8a" to Artifact(
                    "https://raw.githubusercontent.com/debuerreotype/docker-debian-artifacts/dist-arm64v8/bookworm/slim/oci/blobs/rootfs.tar.gz",
                    "e8aec582d9747d2837a39db4c7b4a443b1e28562159b1ad600f6237f25b83900"
                ),
                "x86_64" to Artifact(
                    "https://raw.githubusercontent.com/debuerreotype/docker-debian-artifacts/dist-amd64/bookworm/slim/oci/blobs/rootfs.tar.gz",
                    "4f533ded413922a274cb1da49863b31e97ccade8007d1238b7644a7534bc3200"
                )
            )
        ),
        Distro(
            id = "alpine",
            family = "alpine",
            name = "Alpine Linux 3.20",
            tag = "musl · BusyBox ash · apk · ~4 MB · leve",
            description = "Minirootfs oficial, leve e rápida. Usa apk e ash (sem bash). " +
                "Ótima para testar o proot e para aparelhos com pouco espaço.",
            sizeMb = 4,
            light = true,
            artifacts = mapOf(
                "arm64-v8a" to Artifact(
                    "https://dl-cdn.alpinelinux.org/alpine/v3.20/releases/aarch64/alpine-minirootfs-3.20.3-aarch64.tar.gz",
                    "041fa34a81788242df9e78fa69b97ab45b8ec47ddbf88864755610414a7bf3de"
                ),
                "x86_64" to Artifact(
                    "https://dl-cdn.alpinelinux.org/alpine/v3.20/releases/x86_64/alpine-minirootfs-3.20.3-x86_64.tar.gz",
                    "d4e6fd67dcf75e40c451560ac7265166c2b72a0f38ddc9aae756a7de3d1efa0c"
                )
            )
        ),
        Distro(
            id = "void",
            family = "void",
            name = "Void Linux (glibc)",
            tag = "glibc · bash · xbps · ~44 MB · leve",
            description = "Rootfs oficial do Void Linux com glibc, bash e o gerenciador de pacotes " +
                "xbps. Leve, sem systemd e com pacotes atualizados.",
            sizeMb = 44,
            light = true,
            artifacts = mapOf(
                "arm64-v8a" to Artifact(
                    "https://repo-default.voidlinux.org/live/current/void-aarch64-ROOTFS-20250202.tar.xz",
                    "01a30f17ae06d4d5b322cd579ca971bc479e02cc284ec1e5a4255bea6bac3ce6"
                ),
                "x86_64" to Artifact(
                    "https://repo-default.voidlinux.org/live/current/void-x86_64-ROOTFS-20250202.tar.xz",
                    "3f48e6673ac5907a897d913c97eb96edbfb230162731b4016562c51b3b8f1876"
                )
            )
        ),
        Distro(
            id = "kali",
            family = "debian",
            name = "Kali Linux (NetHunter)",
            tag = "glibc · bash · apt · ferramentas Kali · ~126 MB",
            description = "Rootfs oficial do Kali Linux (NetHunter, variante minimal). Tem apt com os " +
                "repositórios do Kali e as ferramentas de segurança (nmap, sqlmap, Metasploit...). " +
                "É maior que os outros sistemas. Interface visual não disponível neste sistema.",
            sizeMb = 126,
            light = false,
            artifacts = mapOf(
                "arm64-v8a" to Artifact(
                    "https://kali.download/nethunter-images/current/rootfs/kali-nethunter-rootfs-minimal-arm64.tar.xz",
                    "96aeced81a857a987715a14417af05c2934e3e19052d6151c398a1c215448b60"
                ),
                "x86_64" to Artifact(
                    "https://kali.download/nethunter-images/current/rootfs/kali-nethunter-rootfs-minimal-amd64.tar.xz",
                    "612e81433fe4adfaff96743ecdf6f0caea39a7e148808b5ededc34eca1c49c1a"
                )
            )
        )
    )

    fun byId(id: String): Distro? = all.firstOrNull { it.id == id }
}
