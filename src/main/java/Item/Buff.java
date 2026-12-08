package Item;

import Main.Main;

//DB 버프목록과 일치하는 메소드가 있을 경우 DB에 있는 특정 계수를 증감
//DB 알고리즘: 버프는 DB에 고유번호(=인덱스) 로 저장됨. sqlite는 1부터 시작
//버프 선택 알고리즘: 버프 테이블을 확보하여 Runnable[] 실행
//게임 시작시 다시 실행하여 계수 초기화

//메소드가 들어있는 배열을 만들고, 나중에 따로 실체를 만들어 인덱스 번호로 메소드를 호출하는 방식은 안되나?
// -> Runnable[]

public class Buff {
    float graphMax = 1.0f; // 그래프 상한선
    float graphMin = 1.0f; // 그래프 하한선
    float graphUp = 1.0f; // 그래프 변동 계수
    float graphDown = 1.0f; // 그래프 변동 계수
    float startCrd = 1.0f; // 시작 자금 계수
    float promotionCrd = 1.0f; // 승진 자금 계수

    public Runnable[] bufflist;

    public Buff() { //생성이 안된 상태라 생성자 꼼수
        bufflist = new Runnable[] {
                this::C5000k,
                this::bback,
                this::riskUp,
                this::elect,
                this::HRHR,
                this::lowDefence
        };
    }

//    public void getId(List<Stock> stocks, int index) {
//
//    }

    void C5000k() { //기초 자금, 시작 자금 +5,000,000
        //index = 0
        startCrd += 5000000;
    }

    void bback() { //빽, 승진 필요액 -0.3
        //index = 1
        promotionCrd -= 0.3f;
    }

    void riskUp() { //리스크 상승, 그래프 하강 +0.3
        //index = 2
        graphDown += 0.3f;
    }

    void elect() { //전자 호황, 특정 종목 그래프 상승 +0.5
        //index = 3

    }

    void HRHR() { //High Risk, High Return. 그래프 상승/하강 0.5배 증가
        //index = 4
        graphUp += 0.5f;
        graphDown += 0.5f;
    }

    void lowDefence() { //저점 방어, 그래프 하강 -0.4
        //index = 5
        graphDown -= 0.4f;
    }
}