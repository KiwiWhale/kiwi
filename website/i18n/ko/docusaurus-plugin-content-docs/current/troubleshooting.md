# 문제 해결

봇이 출력한 메시지를 아래에서 찾으세요.

## `Missing configuration 'discord.token'`

작업 디렉터리의 `kiwi.properties`에 `discord.token`을 넣거나 `DISCORD_TOKEN` 환경 변수를 설정하세요.

## 명령어가 보이지 않을 때

- `bot`, `applications.commands` 스코프로 봇을 초대하세요.
- 개발 중에는 `discord.devGuild`를 설정하세요. 전역 명령어는 나타나기까지 시간이 걸릴 수 있습니다.

## `Disallowed intents`

봇이 메시지 내용이나 멤버처럼 권한이 필요한 것을 구독하고 있습니다. 디스코드 개발자 포털의 **Bot**에서 해당
인텐트를 켜세요.

## `Voice needs libdave`

라이브러리를 `./lib`에 넣거나 `kiwi.voice.libdave`에 파일 경로를 지정하세요. [음성](voice.md)을 참고하세요.

## `Playing this needs ffmpeg`

Ogg Opus가 아닌 파일은 ffmpeg를 거칩니다. Mac에서는 `brew install ffmpeg`를 실행하세요.

## `ffmpeg could not read the audio`

ffmpeg가 읽을 수 있는 음성 파일이 아니거나 다운로드가 덜 된 파일입니다. `ffprobe file.mp3`로 확인하세요.

## 음성 모듈이 없을 때

`kiwi-voice`는 Java 22 이상에서만 빌드에 포함됩니다. `java -version`을 확인하세요.

## `Switch these on before the bot can connect`

봇이 쓰는 특권 인텐트가 개발자 포털에서 꺼져 있습니다. 메시지에 나온 주소를 열고 안내된 스위치를 켜세요.

## 디버그 모드

`kiwi.debug=true`(또는 `KIWI_DEBUG=true`)면 게이트웨이 이벤트, Discord 요청, 상호작용을 걸린 시간과 결과와 함께
출력합니다. 토큰과 사용자가 입력한 내용은 출력하지 않습니다.
