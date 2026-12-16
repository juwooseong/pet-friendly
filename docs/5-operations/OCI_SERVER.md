# OCI 서버 (OCI_SERVER)

> 2026-12-15 기준. 클라우드 배포(`TSK-INF-006`)에 쓸 Oracle Cloud(OCI) Always Free 서버. 2026-12-15부터 PetSpot 운영 서버 (https://petspot.duckdns.org, 배포는 [DEPLOYMENT.md](DEPLOYMENT.md) 8장) (운영은 계속 로컬 Docker, [DEPLOYMENT.md](DEPLOYMENT.md)).

---

## 1. 서버

| 항목 | 값 |
|---|---|
| 이름 | `main-arm-01` |
| 리전 · AD | Japan Central (Osaka) `ap-osaka-1` · `AP-OSAKA-1-AD-1` |
| 모양 | `VM.Standard.A1.Flex` (ARM) · 2 OCPU · 메모리 12 GB · 네트워크 2 Gbps |
| 디스크 | 부트 볼륨 100 GB (`/` 96 GB) + 스왑 파일 4 GB |
| OS | Ubuntu 24.04.5 LTS `aarch64`, 커널 `7.0.0-*-oracle` (이미지 `Canonical-Ubuntu-24.04-aarch64-2026.11.05-0`, 2026-12-15 부트 볼륨 교체. 처음 20.04는 지원 종료라 바꿈) |
| 시간대 | `Asia/Seoul` |
| 공인 IP | `129.225.204.237` **예약 IP** `main-arm-01-ip` (2026-12-15부터. 처음 임시 IP는 129.225.157.154) |
| 도메인 | `petspot.duckdns.org` → 공인 IP. IP가 바뀌면 `curl "https://www.duckdns.org/update?domains=petspot&token=<.secrets/duckdns 토큰>&ip=<IP>"` |
| 사설 IP | `10.0.0.24` |
| 로그인 계정 | `ubuntu` (비밀번호 없음, 키로만) |

**ARM 서버**다. Docker 이미지는 `linux/arm64`로 빌드해야 한다 (`docker buildx build --platform linux/arm64`). `postgis/postgis` 공식 이미지가 arm64를 내는지 배포 전에 확인한다.

## 2. OCI 리소스

| 리소스 | 이름 | 비고 |
|---|---|---|
| 인스턴스 | `main-arm-01` | 위 표 |
| VCN | `main-arm-01-vcn` | 서브넷 `public subnet-main-arm-01-vcn`. **서버가 쓰는 네트워크, 지우지 않는다** |
| 부트 볼륨 | `main-arm-01 (Boot Volume)` | 100 GB (24.04, 2026-12-15 생성). 20.04 볼륨은 교체 후 지움. 무료 한도는 부트+블록 합계 200 GB |
| 보안 목록 | `main-arm-01-vcn` 기본 | 들어오는 규칙: TCP 22·80·443(전체), ICMP |
| Resource Manager 스택 | `main-arm-01` | 2026-12-08 처음 만들 때 쓴 스택. apply 작업은 용량 부족으로 실패(VCN만 만들어짐) |

- **스택에서 `Destroy`를 누르지 않는다.** Terraform이 위 VCN을 지우려 해서 서버 네트워크가 끊긴다. 스택을 정리하려면 `Delete stack`만 쓴다 (리소스는 남음). 남겨 둬도 비용은 없다.
- 블록 볼륨은 없다. 예약 공인 IP 1개(무료 한도 1개)를 쓴다. 인스턴스를 지워도 IP는 남는다.
- 백업: Object Storage 버킷 `petspot-backups`(비공개, 쓰기 전용 사전 인증 URL), 부트 볼륨 백업 정책 `petspot-weekly-3`. 자세한 것은 [RUNBOOK.md](RUNBOOK.md) 5장.
- 포트를 새로 열 때는 **OCI 보안 목록과 서버 안 `iptables` 둘 다** 연다 (4장).
- **메타데이터의 `ssh_authorized_keys`는 바꿀 수 없다** (OCI가 거부). 부트 볼륨을 교체하면 새 OS는 처음 넣은 키(`ssh-key-2026-12-08`, 분실)로 부팅하므로, 교체 뒤에는 7장 콘솔 복구로 키를 다시 넣어야 한다.
- 계정은 **PAYG**(2026-12-15 전환). Free Tier 계정이면 사용률이 낮은 Always Free 인스턴스를 Oracle이 정지시킬 수 있어 바꿨다. Always Free 한도(A1 4 OCPU·24 GB, 블록 200 GB, 볼륨 백업 5개, 예약 IP 1개, Object Storage 20 GB) 안에서는 0원이다.
- 과금 감시: 예산 `free-guard`(월 1달러), 실제 비용이 100%(1달러)에 이르면 계정 메일로 알림. 새 리소스를 만들 때는 무료 한도 안인지 먼저 본다.

## 3. 접속

```bash
ssh oci-arm          # 아래 ~/.ssh/config가 있을 때
# 또는
ssh -i .secrets/oci/oci_main_arm_01_ed ubuntu@129.225.204.237
```

`~/.ssh/config` (Windows는 `C:\Users\<사용자>\.ssh\config`):

```
Host oci-arm
  HostName 129.225.204.237
  User ubuntu
  IdentityFile ~/.ssh/oci_main_arm_01_ed
  IdentitiesOnly yes

# code-server 터널 (아래 3-1)
Host oci-code
  HostName 129.225.204.237
  User ubuntu
  IdentityFile ~/.ssh/oci_main_arm_01_ed
  IdentitiesOnly yes
  LocalForward 18080 127.0.0.1:8080
  ExitOnForwardFailure yes
```

### 3-1. code-server (브라우저 VS Code, 2026-12-16)

비밀번호: `.secrets/oci/code-server.env`. 두 가지로 접속한다.

| 방법 | 접속 | 필요한 것 |
|---|---|---|
| **Tailscale** (어디서나, 휴대폰 포함) | https://main-arm-01.tailac7a37.ts.net | 기기에 Tailscale 앱 + 같은 계정 로그인 |
| SSH 터널 | `ssh -N oci-code`를 켜 둔 채 http://localhost:18080 | SSH 키 |

**Tailscale** (tailnet `tailac7a37.ts.net`, 계정은 사용자 Gmail):
- 서버 노드 `main-arm-01`, Tailscale IP `100.108.53.29`. `tailscaled` 서비스로 부팅 시 자동 연결.
- `tailscale serve --bg --https=443 http://127.0.0.1:8080`으로 code-server를 **tailnet 안에서만** HTTPS로 연다 (인증서 자동). 확인: `tailscale serve status`, 끄기: `sudo tailscale serve --https=443 off`.
- 관리 콘솔에서 MagicDNS·HTTPS Certificates·Serve를 켰다. **Funnel(인터넷 공개)은 쓰지 않는다.**
- 공인 443(Caddy, 운영 사이트)과 겹치지 않는다: tailnet으로 들어온 443만 Tailscale이 가로챈다. 다만 서버 안에서 자기 tailnet 주소로 curl하면 Caddy로 가서 실패한다 (시험은 다른 기기에서).
- 서버 노드는 **키 만료를 껐다** (2026-12-16, 관리 콘솔 Machines → Disable key expiry). 다른 기기는 180일마다 다시 로그인한다.

| 항목 | 값 |
|---|---|
| 버전 | code-server 4.150 (Code 1.150), 공식 스크립트로 deb 설치. 업데이트도 같은 스크립트 |
| 서비스 | `systemctl status code-server@ubuntu` (부팅 시 자동 시작) |
| 설정 | `~/.config/code-server/config.yaml` (권한 600): `bind-addr: 127.0.0.1:8080`, `auth: password` |
| 작업 폴더 | `~/dev/pet-friendly` (운영용 `~/pet-friendly`와 따로 clone. **운영 폴더는 편집하지 않는다**) |
| 확장 | Open VSX 마켓플레이스 (MS 마켓플레이스 전용 확장은 없음) |
| 공통 설정 | `~/.local/share/code-server/User/settings.json` (서버에 있어 모든 기기 공통): Restricted Mode 끔(`security.workspace.trust.enabled: false`, 신뢰 여부가 브라우저마다 따로라 새 기기마다 확장이 꺼짐), 내장 Copilot 채팅 숨김, Claude Code는 사이드바. 화면 배치·열린 파일은 브라우저마다 따로 저장된다 |
| git | 사용자 정보는 로컬 PC와 같음 (`git config --global`). `~/dev/pet-friendly`의 origin은 SSH(`git@github.com:juwooseong/pet-friendly.git`)라 push 가능. 운영 `~/pet-friendly`는 HTTPS 그대로라 pull만 된다 |
| GitHub 키 | `~/.ssh/github_main_arm_01` (ed25519, 서버에서 생성, 서버 밖으로 복사하지 않음). 저장소 **Deploy key(쓰기 허용)** 로 등록해 이 저장소에만 쓸 수 있다. 서버를 잃으면 GitHub에서 이 키를 지운다 |
| Claude Code | CLI `~/.local/bin/claude` (공식 설치 스크립트, 자동 업데이트) + code-server 확장 `anthropic.claude-code` (Open VSX). 사용자의 claude.ai 계정으로 로그인 |
| Claude Code 안전 설정 | `~/.claude/settings.json`: 운영 `~/pet-friendly` 편집·`.env` 읽기·`sudo`·`~/.ssh`·code-server 설정 읽기 **금지**, `docker`·운영 폴더 git·강제 push는 **매번 확인**. 메모리(`~/.claude/projects/-home-ubuntu-dev-pet-friendly/memory/`)에 "여기는 운영 서버, `~/dev`에서만 작업" 규칙과 PC의 작업 규칙(자동 merge·push, 최소 테스트)을 넣었다 |
| 개발용 DB·Redis | `docker-compose.dev-server.yml` (프로젝트 `petspot-dev`, 컨테이너 `petspot-dev-db`·`petspot-dev-redis`). `127.0.0.1:5433`(PostGIS, `petspot_db` 개발용·`petspot_test` 테스트용), `127.0.0.1:6379`. 로컬 PC와 같은 포트·DB 이름이라 설정을 바꾸지 않고 `./gradlew test`(전체 통과 확인), `bootRun`이 된다. 비밀값은 `~/dev/pet-friendly/.env`(운영 `.env`와 별개, 공공데이터 배치 꺼짐). **운영 데이터는 넣지 않는다.** `bootRun`은 8080을 code-server가 쓰므로 `SERVER_PORT=8090 ./gradlew bootRun`. 이 clone의 파일 일부가 권한 600이라 `docker/postgres/init-postgis.sql`을 644로 바꿨다 (컨테이너가 못 읽으면 `petspot_test`가 안 생김) |
| 개발 서버 (휴대폰·DeX) | **항상 켜짐** (2026-12-16): systemd 사용자 서비스 `petspot-dev-backend`(`SERVER_PORT=8090 ./gradlew bootRun --no-daemon`, 개발 DB)·`petspot-dev-frontend`(`VITE_API_BASE_URL=/api/v1 VITE_API_PROXY_TARGET=http://localhost:8090 npx vite`, 3000), 파일은 `~/.config/systemd/user/`. `loginctl enable-linger ubuntu`로 재부팅 뒤에도 로그인 없이 뜬다. 주소: `tailscale serve --bg --https=8443 http://127.0.0.1:3000` → https://main-arm-01.tailac7a37.ts.net:8443 (tailnet 전용, 설정은 재부팅해도 유지). `sudo tailscale set --operator=ubuntu`를 해 둬서 serve에 sudo가 필요 없다. Vite `allowedHosts`에 `.ts.net`. 프런트는 바로 반영, 백엔드 코드를 바꾸면 `systemctl --user restart petspot-dev-backend`. 로그 `journalctl --user -u petspot-dev-backend -f`. 끄기: `systemctl --user disable --now petspot-dev-backend petspot-dev-frontend`, 주소 내리기 `tailscale serve --https=8443 off`. Claude Code 셸에서는 `XDG_RUNTIME_DIR=/run/user/1001`을 줘야 `systemctl --user`가 된다 |
| tmux | 3.4, 설정 `~/.tmux.conf`(마우스·확장 키·알림 전달). `cc` 명령(`~/.local/bin/cc`)이 tmux 세션 `claude`에 Claude Code를 띄우거나 다시 붙는다. 떼기 `Ctrl+b d`. 터미널·브라우저를 닫아도 유지되지만 재부팅(자동 업데이트 04:30)하면 사라진다 |

- **서버 밖으로 포트를 열지 않는다.** 8080은 `127.0.0.1`에만 묶여 있어 SSH 터널이나 Tailscale로만 접속된다. `ubuntu`는 docker 그룹이라 사실상 root이고 운영 `.env`가 같은 서버에 있으므로, 공개 도메인·보안 목록에 8080을 추가하지 않는다.
- 로컬 포트를 18080으로 한 것은 로컬 개발 API가 8080을 쓰기 때문.
- 개발 도구 (2026-12-16): OpenJDK 17 (`openjdk-17-jdk-headless`, Ubuntu 저장소), Node.js 24 + npm (NodeSource 저장소 `setup_24.x`). CI·Dockerfile과 같은 버전. `~/dev/pet-friendly`에서 `./gradlew compileJava`·`npm ci && npm run build` 통과 확인. 자동 보안 업데이트로 같이 갱신된다.
- 서버에서 백엔드 테스트를 돌릴 때는 운영 DB(`petspot-db`)를 쓰지 않는다. 운영 컨테이너는 포트를 공개하지 않으므로 테스트용 DB가 따로 필요하다.

## 4. 기본 설정 (2026-12-15)

| 항목 | 설정 | 파일 |
|---|---|---|
| 패키지 | 설치 직후 전체 업그레이드 | |
| 자동 보안 업데이트 | 켬(이미지 기본). 재부팅이 필요하면 **04:30 자동 재부팅**, 안 쓰는 의존성 정리 | `/etc/apt/apt.conf.d/52petspot-unattended` |
| 시간대 | `Asia/Seoul` (배치가 03:00·03:30 기준) | |
| 스왑 | 4 GB 파일, `vm.swappiness=10` | `/swapfile`, `/etc/fstab`, `/etc/sysctl.d/99-swappiness.conf` |
| 로그 | journald 최대 500 MB | `/etc/systemd/journald.conf.d/size.conf` |
| SSH | root 로그인 끔, 비밀번호·키보드 인증 끔 (키로만) | `/etc/ssh/sshd_config.d/50-petspot-hardening.conf` |
| 서비스 | `rpcbind`(111) 끔 | |
| 방화벽 | OCI 이미지의 `iptables` 규칙에 80·443 추가, `netfilter-persistent`로 저장. **`ufw`는 쓰지 않는다** (OCI 규칙과 충돌) | `/etc/iptables/rules.v4` |
| Docker | Docker CE 29 + Compose 플러그인(arm64, Docker 공식 저장소). `ubuntu`는 `docker` 그룹. 컨테이너 로그 10 MB × 3개 | `/etc/docker/daemon.json` |

- 재부팅 후 모두 유지되는 것과, 컨테이너가 연 80번에 밖에서 접속되는 것을 확인했다 (nginx 시험 후 지움).
- **Docker가 공개한 포트(`-p`)는 `iptables` INPUT 규칙을 거치지 않는다.** 방화벽으로 막히지 않으므로 배포용 compose에서는 DB·Redis 포트를 공개하지 않거나 `127.0.0.1:`에만 묶는다. 밖에 여는 포트는 80·443만.
- 포트를 새로 열 때: `sudo iptables -I INPUT 5 -p tcp -m state --state NEW -m tcp --dport <포트> -j ACCEPT && sudo netfilter-persistent save` + OCI 보안 목록에 같은 규칙.

## 5. 키 보관

키는 **git에 올리지 않는다**. 프로젝트의 `.secrets/`(`.gitignore`에 등록)와 사용자 `~/.ssh/`에 같은 파일을 둔다.

| 파일 (`.secrets/oci/`) | 종류 | 용도 |
|---|---|---|
| `oci_main_arm_01_ed` / `.pub` | ed25519 | **서버 로그인용**. 서버 `authorized_keys`에 등록됨 |
| `code-server.env` | 비밀번호 | code-server 로그인 (3-1) |
| `server.env` | 서버 `.env` 사본 | 운영 DB 비밀번호·JWT 키 등. 서버를 다시 만들 때 |
| `oci_main_arm_01` / `.pub` | RSA 4096 | **시리얼 콘솔 복구용**. OCI 콘솔 연결은 RSA 키만 받는다. 서버 로그인에는 등록되어 있지 않음 |

- 서버 `~/.ssh/authorized_keys`에는 `main-arm-01`(ed25519) 한 줄만 있다. 메타데이터에 남아 있는 분실 키(`ssh-key-2026-12-08`)는 지웠다.
- 다른 PC로 옮길 때는 `.secrets/oci/`를 안전한 경로(USB·비밀번호 관리자)로 복사하고, Windows에서는 개인 키 권한을 본인만 읽게 한다: `icacls <키> /inheritance:r /grant:r "%USERNAME%:F"`.
- OCI API 키(CLI용)는 `~/.oci/config`, `~/.oci/oci_api_key.pem`에 있다. 프로젝트로 복사하지 않았다.

## 6. SSH를 잃었을 때 (시리얼 콘솔 복구)

2026-12-15에 두 번(처음 키 분실, 24.04 부트 볼륨 교체 뒤) 이 절차로 복구했다. 서버를 한 번 재부팅한다.

1. 콘솔 연결 만들기 (RSA 공개 키, OCI CLI):
   ```bash
   oci compute instance-console-connection create --instance-id <인스턴스 OCID> \
     --ssh-public-key-file .secrets/oci/oci_main_arm_01.pub --wait-for-state ACTIVE
   ```
   결과의 `connection-string`을 쓰거나, `~/.ssh/config`에 프록시를 적는다:
   ```
   Host oci-console-proxy
     HostName instance-console.ap-osaka-1.oci.oraclecloud.com
     Port 443
     User <콘솔 연결 OCID>
     IdentityFile ~/.ssh/oci_main_arm_01
   Host oci-console
     HostName <인스턴스 OCID>
     ProxyJump oci-console-proxy
     IdentityFile ~/.ssh/oci_main_arm_01
     HostKeyAlgorithms +ssh-rsa
     PubkeyAcceptedAlgorithms +ssh-rsa
   ```
2. **내 PC 터미널**에서 `ssh oci-console` (OCI Cloud Shell이 아님). 연결해 둔 채 OCI 콘솔에서 인스턴스 **Reboot**.
3. 재부팅 직후 Esc를 연타 → GRUB 대기 시간이 0초라 메뉴를 지나 `grub>` 명령줄로 들어간다. 24.04는 `/boot`가 따로 16번 파티션이다 (`ls (hd0,gpt16)/`로 `vmlinuz` 확인):
   ```
   set root=(hd0,gpt16)
   linux /vmlinuz root=LABEL=cloudimg-rootfs rw console=ttyAMA0 init=/bin/bash
   initrd /initrd.img
   boot
   ```
   (20.04 때는 `set root=(hd0,gpt1)`, `/boot/vmlinuz`, `/boot/initrd.img`)
4. `#` 프롬프트에서 공개 키 추가 (시리얼 콘솔은 긴 줄 붙여넣기에서 글자가 빠지므로 짧은 ed25519 키를 쓴다):
   ```
   printf '\n<ed25519 공개 키 한 줄>\n' >> /home/ubuntu/.ssh/authorized_keys
   tail -2 /home/ubuntu/.ssh/authorized_keys     # 확인
   sync
   exec /sbin/init
   ```
5. `login:`이 보이면 터미널 창을 닫거나 Enter 후 `~.`으로 나온다 (안 되면 창을 닫는다). `ssh oci-arm`으로 확인한 뒤 콘솔 연결을 지운다 (`oci compute instance-console-connection delete`).

- 화면의 Run command(Management 탭)로는 고칠 수 없다. `ocarun` 계정으로 실행돼 `ubuntu`의 키 파일을 쓸 권한이 없다.

## 7. 만든 과정 (2026-12-08 ~ 12-15)

- A1(무료 ARM)은 오사카에서 용량 부족이 잦아, Resource Manager로 만들다 실패한 뒤 재시도 스크립트로 확보했다.
- 스크립트: `~/.oci/retry.sh` (프로젝트 밖). `ghcr.io/oracle/oci-cli` 컨테이너(`oci-retry`, `~/.oci`를 마운트)에서 `oci compute instance launch`를 150초마다 반복하고, 같은 이름의 인스턴스가 있으면 멈춘다. 요청 과다(429)는 3분 대기.
- 결과: 2026-12-11 21:35, 52번째 시도에서 생성. `oci-retry` 컨테이너는 2026-12-15에 지웠다. 다시 쓸 때는 스크립트 안의 이름·서브넷·이미지를 확인하고 컨테이너를 새로 띄운다.
- 2026-12-15: 부트 볼륨을 Ubuntu 24.04로 교체(인스턴스·IP 유지, 약 1분), 콘솔로 키 복구, 4장 기본 설정.

## 8. 남은 일

- [x] OS를 Ubuntu 24.04로 교체 (2026-12-15)
- [x] 기본 설정: 업데이트, 시간대, 스왑, 로그, 자동 보안 업데이트·재부팅 (2026-12-15)
- [x] 방화벽: OCI 보안 목록과 서버 `iptables`에서 80·443 열기 (2026-12-15)
- [x] Docker·Compose 설치 (2026-12-15)
- [x] 유휴 회수 대비: 계정 PAYG 전환 (2026-12-15)
- [x] PetSpot 배포: `docker-compose.prod.yml`, Caddy HTTPS, DuckDNS 도메인, 데이터 이전 (2026-12-15)
- [x] 예약 공인 IP로 바꾸고 DuckDNS 갱신 (2026-12-15)
- [x] DB·사진 매일 백업(서버 7일 + Object Storage), 부트 볼륨 주 1회 백업, GitHub Actions 가동 감시 (2026-12-15)
- [ ] 도메인·HTTPS, 예약 공인 IP, 카카오 지도 콘솔에 도메인 등록
- [ ] DB 백업을 서버 밖(Object Storage 등)으로
