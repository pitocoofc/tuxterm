# TuxTerm

Emulador de terminal Linux para Android, no estilo Termux, com foco em
**compatibilidade**: roda distribuições Linux completas (glibc) via **proot**,
sem root e sem depender dos pacotes do Termux.

## O que ele faz

- Instala, com um toque, imagens oficiais de:
  - **Ubuntu 24.04 LTS** (ubuntu-base, glibc, bash, apt) — ~30 MB
  - **Debian 12 Bookworm** (slim, glibc, bash, apt) — ~28 MB · leve
  - **Alpine Linux 3.20** (musl, BusyBox ash, apk) — ~4 MB · leve
  - **Void Linux** (glibc, bash, xbps) — ~44 MB · leve
  - **Kali Linux (NetHunter minimal)** (glibc, bash, apt, ferramentas Kali) — ~126 MB
- Baixa o rootfs direto da fonte oficial e confere o **SHA-256** antes de extrair.
- Extrai tudo dentro do armazenamento privado do app (sem root, sem permissões extras).
- Abre um terminal real (PTY com `forkpty`, edição de linha, cores de 256/truecolor)
  rodando o shell da distribuição dentro do proot.
- Teclas extras: `ESC`, `CTRL`, `TAB`, `^C`, setas, `|`, `-`, `/`, `~`, colar e abrir teclado.
- Depois de instalar a distribuição, oferece uma tela de **pacotes essenciais**
  (nano, git, curl/wget, Python 3, pip, Node.js + npm, compilador C/C++, SSH, unzip/zip)
  com o tamanho aproximado de cada um. O app baixa e instala sozinho com `apt`, `apk` ou `xbps`.
- Na mesma tela, para Kali/Ubuntu/Debian/Alpine/Void, há a seção
  **Ferramentas Kali (segurança)**: nmap, sqlmap, hydra, nikto, tshark e, no Kali,
  Metasploit e `kali-linux-headless`.
- **Roda em segundo plano**: um serviço em primeiro plano com notificação mantém o
  terminal ativo quando você sai do app. O botão **Parar** da notificação desliga.
- **Checagem de administrador (root)**: o cartão "Permissão de administrador" mostra se o
  Android tem `su`/Magisk, testa o root real sob pedido e explica que dentro das distros
  você já é root (uid 0 simulado pelo proot).
- **Interface visual no navegador** em `http://localhost:8080`, disponível só nos sistemas
  leves (Alpine, Debian, Void): terminal por comandos, navegador de arquivos e informações
  do sistema. O servidor escuta apenas em 127.0.0.1 (não sai do aparelho).
- Suporta `arm64-v8a` e `x86_64`.

## Como obter o APK

O APK é compilado no **GitHub Actions** a cada push:

1. Abra a aba **Actions** do repositório.
2. Entre no workflow **Build APK** mais recente.
3. Baixe o artefato **TuxTerm-debug** (arquivo `TuxTerm-debug.apk`).
4. No celular, permita "instalar apps desconhecidos" e instale o APK.

Também é possível baixar direto por linha de comando (com o GitHub CLI):

```bash
gh run download -R pitocoofc/tuxterm -n TuxTerm-debug
```

## Como usar

1. Abra o TuxTerm e toque em **Instalar** na distribuição desejada.
2. Espere o download e a extração.
3. Toque em **Abrir terminal**.
4. No aviso de pacotes essenciais, toque em **Escolher pacotes** (ou no botão **Pacotes**
   do cartão da distribuição) e marque o que quer instalar.
5. Dentro do Ubuntu/Debian/Kali: `apt update && apt install ...` como normalmente.
   No Alpine use `apk add ...`; no Void use `xbps-install -S ...`.
6. Para a interface visual: em uma distro leve instalada toque em **Interface visual**.
   O app abre o navegador em `http://localhost:8080` (também funciona digitando esse
   endereço no Chrome do celular enquanto o serviço estiver ativo).

## Limitações e avisos

- É um app experimental, fora da Play Store. Alguns fabricantes (Xiaomi, Huawei,
  Samsung em modo padrão) bloqueiam `ptrace` para apps, e o proot precisa disso.
  Se o terminal fechar na hora, verifique opções de desenvolvedor / restrições do fabricante.
- Não tem root real: dentro da distribuição você é "root" falso (uid 0 via proot).
- A interface visual é uma página local simples (comandos, arquivos e informações), não um
  desktop gráfico. Ela só aparece para Alpine, Debian e Void; Kali e Ubuntu ficam de fora.
- O Kali NetHunter é uma imagem de ~126 MB e o download pode demorar. As ferramentas
  pesadas (Metasploit, kali-linux-headless) precisam de bastante espaço livre.
- Não acessa portas abaixo de 1024 nem serviços do sistema.
- Não é o Termux: não compartilha os pacotes dele e não usa `/data/data/com.termux`.
- O download inicial precisa de internet. Depois disso, o rootfs funciona offline.
- O armazenamento é o do app: desinstalar o TuxTerm apaga as distribuições e o que
  você instalou nelas.

## Compilar localmente

Requisitos: JDK 17, Android SDK com plataforma 35, NDK `27.0.12077973`, CMake `3.22.1`.

```bash
./gradlew assembleDebug
# resultado: app/build/outputs/apk/debug/app-debug.apk
```

## Estrutura

- `app/src/main/cpp/ptybridge.c` — bridge JNI do PTY (`forkpty`, `read`, `write`, `ioctl`, `waitpid`).
- `app/src/main/java/com/pitocoofc/tuxterm/` — atividades, catálogo de distros, download/extração,
  proot, serviço em segundo plano (`TuxService`), servidor local (`WebUiServer`) e checagem de root
  (`RootCheck`).
- `app/src/main/assets/www/` — xterm.js + fit addon empacotados offline.
- `app/src/main/assets/webui/` — interface visual servida em `http://localhost:8080`.
- `app/src/main/jniLibs/` — binários estáticos do proot e do loader (arm64-v8a, x86_64).

## Créditos e licenças

Veja [NOTICE.md](NOTICE.md). O TuxTerm é distribuído sob **GPL-3.0**.
