#!/bin/sh
# macOS / Linux: 빌드 후 관리자 프로그램 실행. 시뮬레이터와 로그는 다른 터미널에서 실행 (화면에 명령 안내가 나옴)
cd "$(dirname "$0")"
rm -rf out && mkdir out
javac -encoding UTF-8 -d out $(find src -name '*.java') || exit 1
java -cp out parking.app.ParkingSystemApp
