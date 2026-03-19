# SwitchWall

개인 모드 / 업무 모드를 선택하면, 해당 모드에 맞는 배경화면이 자동으로 적용되는 Android 앱

## 프로젝트 소개
SwitchWall은 사용자가 선택한 모드(개인 / 업무)에 따라 적절한 배경화면을 적용해주는 Android 앱입니다.
단순히 배경화면 변경 기능을 넘어서, 홈 화면 상태를 감지하여 자연스럽게 배경화면이 적용되도록 설계되었습니다.

## 주요 기능
1. 모드 선택 (개인 / 업무)
- 홈 화면 상단 터치 또는 위젯을 통해 모드 변경
- 선택된 모드는 SharedPreferences에 저장되어 유지됨

2. 배경화면 자동 적용
- 선택된 모드에 맞는 이미지 세트 자동 적용
- 홈 화면 진입 시 자연스럽게 배경화면 변경

3. 제스처 기반 배경화면 제어
- 홈 화면 상단 Overlay 영역 터치로 이미지 전환
- 좌/우 터치를 통해 이전 배경화면 / 다음 배경화면 적용
- 사용자의 빠른 수동 전환 가능
  
4. 이미지 관리 기능
- 각 모드별 배경화면 이미지 등록
- 최대 30장까지 추가 가능
- RecyclerView 기반 리스트 관리

5. 상태 감지 기반 처리
- UsageStatsManager를 활용하여 현재 앱 상태 확인
- 홈 런처 진입 여부 판단 후 배경화면 적용

6. Overlay 기반 트리거
- 투명 Overlay를 통해 사용자 인터랙션 감지
- 상태 변화 시 배경화면 변경 실행

## 사용 기술
- Java (Android)
- Foreground Service
- WindowManager (Overlay)
- UsageStatsManager
- WallpaperManager
- RecyclerView
- SharedPreferences

## 문제 해결 경험
1. ANR (응답 없음) 문제 
- 원인: 메인 스레드에서 반복 작업 수행
- 해결: Handler 기반 주기 조절로 부하 감소

2. Overlay 터치 충돌 문제
- 원인: 터치 이벤트가 다른 앱을 방해
- 해결: WindowManager FLAG 및 이벤트 처리 개선

3. UsageStats 데이터 null 문제
- 원인: 권한 미허용 / 데이터 부족
- 해결:
  - 권한 체크 로직 추가
  - 예외 처리 및 fallback 구현

4. 모드 전환 오류
- 원인: 상태 저장과 UI 반영 불일치
- 해결: SharedPreferences 기반 즉시 반영 구조 적용

## UI 구성
- 메인 화면
  - 개인 / 업무 모드 선택 버튼
- 개인 / 업무 모드 설정 화면
  - 잠금화면 / 홈 화면 미리보기
  - 잠금화면 / 홈 화면 적용하기
  - 잠금화면 / 홈 화면 사진 설정

## 느낀 점
SwitchWall 프로젝트를 통해 단순 UI 구현을 넘어 Android 시스템 레벨 기능(Service, Overlay, UsageStats)를 직접 다뤄보며 백그라운드 서비스 안정성과 권한 및 예외 처리를 깊이 이해할 수 있었습니다.
