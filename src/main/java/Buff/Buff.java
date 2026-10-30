package Buff;

public class Buff {
    float graphMax = 1.0f; // 그래프 상한선
    float graphMin = 1.0f; // 그래프 하한선
    float graphRnd = 1.0f; // 그래프 변동 계수
    float startCrd = 1.0f; // 시작 자금 계수
    float endCrd = 1.0f; // 엔딩 수익 계수

//    public static void main(String[] args) {
//        System.out.printf("Hello and welcome!");
//    }
}

//메인으로 import
//!! 버프 선택을 더 빠르게 하려면 어떤 구조로 만들어야 하는가?
//DB 버프목록과 일치하는 메소드가 있을 경우 DB에 있는 특정 계수를 증감
//DB 알고리즘: 버프는 고유번호로 저장됨. DB에 구분자로 저장함
//버프 선택 알고리즘: 버프의 숫자와 갯수를 확보한 후 switch를 통해 버프 갯수만큼 반복하며 메소드 실행
//게임 시작시 다시 실행하여 계수 초기화 or 임시로 쓰던 DB에 합산