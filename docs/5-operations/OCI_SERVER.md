# OCI 서버 (OCI_SERVER)

> 2026-12-15 기준. 클라우드 배포(`TSK-INF-006`)에 쓸 Oracle Cloud(OCI) Always Free 서버. 아직 PetSpot은 올라가 있지 않다 (운영은 계속 로컬 Docker, [DEPLOYMENT.md](DEPLOYMENT.md)).

---

## 1. 서버

| 항목 | 값 |
|---|---|
| 이름 | `main-arm-01` |
| 리전 · AD | Japan Central (Osaka) `ap-osaka-1` · `AP-OSAKA-1-AD-1` |
| 모양 | `VM.Standard.A1.Flex` (ARM) · 2 OCPU · 메모리 12 GB · 네트워크 2 Gbps |
| 디스크 | 부트 볼륨 100 GB (`/` 97 GB) |
| OS | Ubuntu 20.04.6 LTS `aarch64` (이미지 `Canonical-Ubuntu-20.04-aarch64-2025.07.23-0`) |
| 공인 IP | `129.225.157.154` (임시 IP: 재부팅·정지로는 유지, 인스턴스를 다시 만들면 바뀜) |
| 사설 IP | `10.0.0.24` |
| 로그인 계정 | `ubuntu` (비밀번호 없음, 키로만) |

**ARM 서버**다. Docker 이미지는 `linux/arm64`로 빌드해야 한다 (`docker buildx build --platform linux/arm64`). `postgis/postgis` 공식 이미지가 arm64를 내는지 배포 전에 확인한다.

## 2. OCI 리소스

| 리소스 | 이름 | 비고 |
|---|---|---|
| 인스턴스 | `main-arm-01` | 위 표 |
| VCN | `main-arm-01-vcn` | 서브넷 `public subnet-main-arm-01-vcn`. **서버가 쓰는 네트워크, 지우지 않는다** |
| 부트 볼륨 | `main-arm-01 (Boot Volume)` | 100 GB, 인스턴스에 붙어 있음 |
| Resource Manager 스택 | `main-arm-01` | 2026-12-08 처음 만들 때 쓴 스택. apply 작업은 용량 부족으로 실패(VCN만 만들어짐) |

- **스택에서 `Destroy`를 누르지 않는다.** Terraform이 위 VCN을 지우려 해서 서버 네트워크가 끊긴다. 스택을 정리하려면 `Delete stack`만 쓴다 (리소스는 남음). 남겨 둬도 비용은 없다.
- 블록 볼륨·예약 공인 IP는 없다. 도메인을 붙일 때 예약 IP(무료 1개)로 바꾸는 것을 고려한다.
- 보안 목록(방화벽)은 아직 기본값(22번만 열림). 웹을 올릴 때 80·443을 연다 (OCI 보안 목록과 서버 안 `ufw`/`iptables` 둘 다).

## 3. 접속

```bash
ssh oci-arm          # 아래 ~/.ssh/config가 있을 때
# 또는
ssh -i .secrets/oci/oci_main_arm_01_ed ubuntu@129.225.157.154
```

`~/.ssh/config` (Windows는 `C:\Users\<사용자>\.ssh\config`):

```
Host oci-arm
  HostName 129.225.157.154
  User ubuntu
  IdentityFile ~/.ssh/oci_main_arm_01_ed
  IdentitiesOnly yes
```

## 4. 키 보관

키는 **git에 올리지 않는다**. 프로젝트의 `.secrets/`(`.gitignore`에 등록)와 사용자 `~/.ssh/`에 같은 파일을 둔다.

| 파일 (`.secrets/oci/`) | 종류 | 용도 |
|---|---|---|
| `oci_main_arm_01_ed` / `.pub` | ed25519 | **서버 로그인용**. 서버 `authorized_keys`에 등록됨 |
| `oci_main_arm_01` / `.pub` | RSA 4096 | **시리얼 콘솔 복구용**. OCI 콘솔 연결은 RSA 키만 받는다. 서버 로그인에는 등록되어 있지 않음 |

- 서버 `~/.ssh/authorized_keys`에는 처음 만들 때 넣은 `ssh-key-2026-12-08`(개인 키 분실)과 `main-arm-01`(ed25519) 두 줄이 있다. 분실한 키를 다시 찾지 못하면 첫 줄은 지워도 된다.
- 다른 PC로 옮길 때는 `.secrets/oci/`를 안전한 경로(USB·비밀번호 관리자)로 복사하고, Windows에서는 개인 키 권한을 본인만 읽게 한다: `icacls <키> /inheritance:r /grant:r "%USERNAME%:F"`.
- OCI API 키(CLI용)는 `~/.oci/config`, `~/.oci/oci_api_key.pem`에 있다. 프로젝트로 복사하지 않았다.

## 5. SSH를 잃었을 때 (시리얼 콘솔 복구)

2026-12-15에 처음 키를 잃어 이 절차로 복구했다. 서버를 한 번 재부팅한다.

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
3. 재부팅 직후 Esc를 연타 → GRUB 대기 시간이 0초라 메뉴를 지나 `grub>` 명령줄로 들어간다. 여기서:
   ```
   set root=(hd0,gpt1)
   linux /boot/vmlinuz root=LABEL=cloudimg-rootfs rw console=ttyAMA0 init=/bin/bash
   initrd /boot/initrd.img
   boot
   ```
4. `#` 프롬프트에서 공개 키 추가 (시리얼 콘솔은 긴 줄 붙여넣기에서 글자가 빠지므로 짧은 ed25519 키를 쓴다):
   ```
   printf '\n<ed25519 공개 키 한 줄>\n' >> /home/ubuntu/.ssh/authorized_keys
   tail -2 /home/ubuntu/.ssh/authorized_keys     # 확인
   sync
   exec /sbin/init
   ```
5. `login:`이 보이면 Enter 후 `~.`으로 나온다. `ssh oci-arm`으로 확인한 뒤 콘솔 연결을 지운다 (`oci compute instance-console-connection delete`).

- 화면의 Run command(Management 탭)로는 고칠 수 없다. `ocarun` 계정으로 실행돼 `ubuntu`의 키 파일을 쓸 권한이 없다.

## 6. 만든 과정 (2026-12-08 ~ 12-11)

- A1(무료 ARM)은 오사카에서 용량 부족이 잦아, Resource Manager로 만들다 실패한 뒤 재시도 스크립트로 확보했다.
- 스크립트: `~/.oci/retry.sh` (프로젝트 밖). `ghcr.io/oracle/oci-cli` 컨테이너(`oci-retry`, `~/.oci`를 마운트)에서 `oci compute instance launch`를 150초마다 반복하고, 같은 이름의 인스턴스가 있으면 멈춘다. 요청 과다(429)는 3분 대기.
- 결과: 2026-12-11 21:35, 52번째 시도에서 생성. `oci-retry` 컨테이너는 2026-12-15에 지웠다. 다시 쓸 때는 스크립트 안의 이름·서브넷·이미지를 확인하고 컨테이너를 새로 띄운다.

## 7. 남은 일

- [ ] OS 결정: Ubuntu 20.04는 표준 지원 종료(2025-04). 배포 전에 22.04/24.04로 부트 볼륨 교체할지 정한다.
- [ ] 기본 설정: 패키지 업데이트, 시간대, 스왑, 자동 보안 업데이트
- [ ] 방화벽: OCI 보안 목록과 서버 안에서 80·443 열기
- [ ] Docker·Compose 설치, PetSpot arm64 이미지 빌드·배포 (`TSK-INF-006`)
- [ ] 도메인·HTTPS, 예약 공인 IP, 카카오 지도 콘솔에 도메인 등록
- [ ] DB 백업을 서버 밖(Object Storage 등)으로
