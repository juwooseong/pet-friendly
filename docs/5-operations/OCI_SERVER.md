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
| tmux | 3.4, 설정 `~/.tmux.conf`(마우스·확장 키·알림 전달). `cc` 명령(`~/.local/bin/cc`)이 tmux 세션 `claude`에 Claude Code를 띄우거나 다시 붙는다. 떼기 `Ctrl+b d`. 터미널·브라우저를 닫아도 유지되지만 재부팅(자동 업데이트 04:30)하면 사라진다 |
