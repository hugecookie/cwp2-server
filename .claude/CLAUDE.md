# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

모든 응답을 한국어로 작성해주세요.

이 저장소는 **cwp2-server** (Clush WorkPlace 2.0 학습용 백엔드, Spring Boot 4 + Java 21 + Gradle)입니다. PC 클라이언트(Electron + React + TypeScript)는 별도 저장소 `../cwp2-pc`이며, 현재 PC는 가짜 데이터(`src/renderer/src/data/mock.ts`)로 동작한다. API를 새로 만들거나 바꿀 때는 PC 쪽 데이터 모양(타입)과 맞는지 함께 확인한다.

## 프로젝트 개요

- 기본 패키지: `com.clush.cwp2`
- 의존성: `spring-boot-starter-webmvc`, `spring-boot-starter-websocket`, `spring-boot-starter-validation`, `spring-boot-starter-jdbc`, H2·PostgreSQL 드라이버
- DB: 개발은 H2 파일 모드(`./data/`, PostgreSQL 호환 모드), 배포는 PostgreSQL. 접근은 Spring JDBC(`JdbcClient`), 테이블 변경 관리는 Flyway (JPA 쓰지 않음)
- SQL은 H2와 PostgreSQL 양쪽에서 도는 표준 문법만 쓴다. 테스트는 H2 메모리 DB(`test` 프로필)로 돌기 때문에 PostgreSQL 전용 문법은 테스트에서 걸러지지 않고 배포 때 처음 드러난다.
- 설정: `src/main/resources/application.properties`(공통, 기본 프로필 `dev`), `application-dev.properties`(H2 파일), `application-prod.properties`(PostgreSQL, 환경변수 `DB_URL`·`DB_USERNAME`·`DB_PASSWORD`), `src/test/resources/application-test.properties`(H2 메모리)
- 대상 기능: 메신저(실시간 대화는 WebSocket), 알림센터, 과제, 일정
- 배 서버 간 통신(`../선박간_통신규약_설계.md`)은 `com.clush.cwp2.link` 아래에 있다. `id`·`envelope`·`codec`·`frame`·`store`는 Spring 어노테이션 없는 일반 클래스이고, Bean 등록은 `link.config.LinkConfiguration` 한 곳에서만 한다. 테스트도 Spring 없이 생성자로 조립한다(`EnvelopeStoreTest` 참고).
- 배포 전제: 폐쇄망·온프레미스(k8s). 외부 인터넷에 의존하는 라이브러리·호출을 넣지 않는다.

## Git 워크플로우

- 기본 브랜치는 `main`이다. 작업은 브랜치를 따서 하고, PR 올리기 전에 `main` 기준으로 rebase한다 (merge 금지).

```bash
git rebase main
```

- 커밋·push는 요청받았을 때만 한다.

## Gatchas

### 토큰 절약 5가지 규칙
- **이미 읽은 파일은 다시 확인하지 않기**
- **불필요한 도구 호출 차단하기**
- **가능한 호출은 동시에 실행하기**
- **서브에이전트는 요청할 때만, 긴 출력은 `grep`·`head`로 필요한 부분만 보기**
- **이미 설명한 내용은 추가 설명 요청이 없으면 반복하지 않기**

### 작업 절차
- **"선례가 없다"는 검색으로 확인할 것**: 존재는 파일 하나로 증명되지만 부재는 검색으로만 확인된다. 기존에 없는 방식이라며 새 구조를 정당화하기 전에 `grep`으로 실제 확인하고, 확인하지 못했으면 "확인하지 못했다"고 밝힌다.
- **코드만 읽고 "고쳐졌다/맞다"고 답하지 말 것**: 런타임 동작(WebSocket 연결·메시지 브로드캐스트·검증 실패 응답 등)은 코드 해석으로 결론 내지 않는다. 실행·로그·요청 확인을 못 했으면 "코드상으로만 확인, 실행 미확인"이라고 밝힌다.
- **원인 미확정 상태에서 추측성 수정 금지**: 재현·로그로 원인을 확인하기 전에는 "가능성 높은 원인"을 고치는 코드를 넣지 않는다.
- **값·필드를 바꾸기 전에 생산자·소비자를 끝까지 추적할 것**: DTO 필드 이름·타입을 바꾸거나 지우기 전에, 그 값을 만드는 곳과 쓰는 곳(PC 클라이언트 포함)을 모두 찾는다.

### 코드 구조 및 가독성
- **연관된 코드는 반드시 가까이 배치할 것**: 같은 도메인·기능에 속하는 필드, 메서드, 클래스는 물리적으로 묶어서 배치한다.
- **패키지는 도메인 기준으로 나눌 것**: `com.clush.cwp2.<도메인>`(예: `messenger`, `notice`, `task`, `schedule`) 아래에 controller/service/dto 등을 둔다. 처음 도메인을 만들 때 정한 구조를 다음 도메인도 그대로 따른다.
- **기존 구현과 일관된 구조를 따를 것**: 새 기능을 구현하기 전에 같은 유형의 기존 구현(Controller, Service, DTO)을 먼저 읽고 패턴·네이밍·코드 순서를 맞춘다. 스스로 구조를 새로 설계하지 말 것.
- **선례는 한 개가 아니라 분포를 확인할 것**: 비슷해 보이는 파일 하나만 보고 따라가지 말고, 그 패턴이 코드베이스 전반에서 몇 곳에 쓰이는지 세어 다수인지 예외인지 먼저 판별한다.
- **선례에 있는 누락은 복제 대상이 아님**: "기존 패턴 그대로라 문제없다"를 현행 유지의 근거로 쓰지 말 것. 일관성 규칙은 패턴·네이밍·코드 순서를 맞추기 위한 것이다.
- **불필요한 주석 금지**: 자기설명적인 코드엔 주석을 달지 않는다. 진짜 비자명한 부분만 최소한으로 단다.
- **코드 스타일은 기존 파일에 맞출 것**: Java 파일과 `build.gradle`은 **탭 들여쓰기**다. 포맷터 설정이 따로 없으므로 주변 코드 스타일을 수동으로 맞춘다.
	- 한 줄은 120자(탭 4칸 기준) 이내. 넘으면 인자마다 줄을 나눈다. 필드가 3개를 넘는 record는 필드마다 한 줄.
	- 주석은 Javadoc(`/** */`) 대신 멤버 위 `//` 한두 줄. 문장 하나에 한 줄.
	- 생성자·compact constructor의 null 검사는 필드 선언 순서대로 `Objects.requireNonNull(x, "x")`. 컬렉션은 그 뒤에 `List.copyOf`/`Map.copyOf`. 문자열을 받는 `parse()`도 null 검사부터 한다.
	- SQL은 한 줄이면 문자열, 여러 줄이면 텍스트 블록(`"""`). 같은 SQL을 조건에 따라 고르면 `private static final` 상수로 뺀다.

### import 관리
- **와일드카드 import(`*`)를 쓰지 않는다.**
- **기존 import 순서를 변경하지 말 것**: import 블록을 임의로 재정렬하지 않는다. 추가할 때는 기존 순서에 맞게 삽입한다.

### 네이밍
- **동작이 드러나는 이름을 사용할 것**: 함수·변수 이름은 내부 구현이 아닌 실제 동작을 표현해야 한다.
- **프로젝트 내 네이밍 규칙과 일관성을 유지할 것**: 기존 코드의 명명 패턴을 먼저 파악하고 동일하게 적용한다.

### 재사용 및 도메인 분리
- **동일 기능이 이미 존재하면 복제하지 말고 재사용할 것**: 구현 전에 동일한 기능의 클래스·메서드가 있는지 반드시 검색한다.
- **반복 코드가 생기지 않도록 관리할 것**: 같은 로직이 두 곳 이상에 나타난다면 공통화를 우선 검토한다. 단, 성급한 추상화는 피한다.
- **공용 코드에 특정 도메인 로직을 넣지 말 것**: 공용 유틸·설정 클래스에 특정 도메인 분기를 추가하지 말고, 도메인 패키지 안에 따로 둔다.

### API · 에러 처리
- **Controller에서 실패 케이스를 직접 응답하지 말 것**: 특정 실패만 Controller 중간에서 `ResponseEntity.status(...)`로 빠져나오는 분기를 만들지 않는다. 도메인 예외를 정의하고 `@RestControllerAdvice`에서 상태 코드로 매핑한 뒤, 서비스 레이어에서 throw한다. Controller는 단일 흐름을 유지한다.
- **입력 검증은 Bean Validation으로 할 것**: 요청 DTO에 `@NotBlank`, `@Size` 등을 붙이고 Controller 파라미터에 `@Valid`를 쓴다. 같은 검증을 서비스나 Controller에서 `if`로 다시 하지 않는다.
- **분기 때문에 같은 데이터를 두 번 조회하지 말 것**: Controller에서 실패 분기를 만들려고 서비스가 이미 조회한 데이터를 다시 조회하고 있다면, 그 검사는 서비스 레이어로 내려야 한다는 신호다.
- **반복 호출은 서비스 레벨에서 통합할 것**: 호출부에서 여러 ID를 돌며 같은 메서드를 반복 호출한다면, 다건을 받는 메서드를 우선 검토한다.
- **요청/응답에는 DTO를 쓸 것**: 내부 모델(추후 엔티티)을 그대로 응답으로 내보내지 않는다. Java 21이므로 불변 DTO는 `record`를 우선 쓴다.

### WebSocket
- **WebSocket 설정은 한 곳에 둘 것**: 엔드포인트·허용 Origin 설정은 설정 클래스 하나에 모은다. Origin을 `*`로 열어 두지 않는다 (PC 클라이언트 출처만 허용).
- **메시지 형식은 PC와 함께 정할 것**: 서버가 보내는 메시지의 JSON 모양을 바꾸면 PC 쪽 타입·처리 코드도 같이 바뀌어야 한다. 바꾸기 전에 PC 저장소에서 사용처를 찾는다.

### 기획·권한 맥락 검증
- **기능의 대상 사용자와 권한을 먼저 확인할 것**: 기능을 추가하기 전에 누가(관리자/일반 사용자 등) 쓰는 기능인지 확인한다. 코드가 비슷하다는 이유로 다른 기능의 로직을 그대로 복제하지 말 것.
- **설계 단계에서 "누가/어떤 권한으로" 항목을 명시할 것**: 설계 문서에 대상 사용자와 API의 허용 권한을 기록한다.

### 테스트
- **새 기능이라고 테스트를 무조건 추가하지 말 것**: 요청이 있거나 기존 테스트가 깨질 때 고친다.
- **설정·의존성을 건드렸으면 `test`까지 돌리고 보고할 것**: 컨텍스트 로딩 오류는 컴파일이 아니라 `Cwp2ServerApplicationTests`의 기동 단계에서 드러난다. 컴파일 통과만 확인하고 끝내지 않는다.

### 코드 리뷰 보고
- **결론이 아니라 확인 범위를 밝힐 것**: "이상 없음"으로 끝내지 말고 **확인한 것**(읽은 파일, 돌린 명령)과 **확인하지 않은 것**을 함께 적는다.
- **diff 밖을 먼저 볼 것**: 변경된 줄만 보지 말고 "이 저장소에서 이런 Controller·DTO·예외는 어떻게 하는 게 맞나"를 먼저 확정한 뒤 diff를 대조한다.
- **지적을 기각하기 전에 그 사이 수정이 들어갔는지 확인할 것**: `git status`·`git diff`·커밋 이력으로 확인한다.

## 빌드 및 실행 명령어

Windows 환경이므로 `gradlew.bat`(PowerShell에서는 `.\gradlew`)을 쓴다.

```powershell
.\gradlew build          # 빌드 (테스트 포함)
.\gradlew bootRun        # 애플리케이션 실행 (기본 포트 8080)
.\gradlew test           # 전체 테스트 실행
.\gradlew test --tests "com.clush.cwp2.Cwp2ServerApplicationTests"   # 단일 테스트 클래스 실행
.\gradlew compileJava    # 컴파일만
.\gradlew bootJar        # 실행용 jar 생성 (build/libs)
```
