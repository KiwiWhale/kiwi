# 기여하기

[English](CONTRIBUTING.md)

1. 큰 변경은 먼저 이슈를 열어 주세요.
2. JDK 21 이상에서 `./gradlew build`(jar는 `target/`)를 실행합니다.
3. 동작이 바뀌면 테스트를 추가합니다.
   3.x 안에서는 공개 API를 추가만 합니다. 추가했다면 `./gradlew updateKotlinAbi`를 실행하고 `api/` 파일을 커밋하세요.
4. 주석은 코드만으로 설명할 수 없는 곳에 짧게 씁니다.
5. 문서는 영어와 한국어를 함께 고칩니다.
6. 패키지는 역할별로 나눕니다. 어노테이션은 모듈의 `annotation` 패키지에, 새 파일은 함께 동작하는 코드 옆에 둡니다.

IntelliJ 플러그인: `cd kiwi-intellij && ./gradlew buildPlugin` (JDK 25). zip은 `target/`에 생깁니다.

문서 실행: `cd website && npm install && npm start` (한국어는 `npm start -- --locale ko`).
