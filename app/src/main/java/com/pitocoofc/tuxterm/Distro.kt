package com.pitocoofc.tuxterm

/** A rootfs archive pinned by URL and SHA-256. */
data class Artifact(val url: String, val sha256: String)

/** A Linux distribution that can be installed into the app's private storage. */
data class Distro(
    val id: String,
    /** Package manager family: "debian" (apt) or "alpine" (apk). */
    val family: String,
    val name: String,
    val tag: String,
    val description: String,
    val sizeMb: Int,
    val artifacts: Map<String, Artifact>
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
            tag = "glibc · bash · apt · ~28 MB",
            description = "Imagem slim oficial do Debian (debuerreotype). Também usa glibc e apt. " +
                "Boa escolha para servidores, scripts e pacotes estáveis.",
            sizeMb = 28,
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
            tag = "musl · BusyBox ash · apk · ~4 MB",
            description = "Minirootfs oficial, leve e rápida. Usa apk e ash (sem bash). " +
                "Ótima para testar o proot e para aparelhos com pouco espaço.",
            sizeMb = 4,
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
        )
    )

    fun byId(id: String): Distro? = all.firstOrNull { it.id == id }
}
