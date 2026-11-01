package Buff;

//메인으로 import
//DB 버프목록과 일치하는 메소드가 있을 경우 DB에 있는 특정 계수를 증감
//DB 알고리즘: 버프는 DB에 고유번호(=인덱스) 로 저장됨. DB에 구분자로 저장함. sqlite는 1부터 시작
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
    float endCrd = 1.0f; // 엔딩 수익 계수

    void load() { // 목록 불러오기 & 합산
        graphMax = 1.0f; //계수 초기화
        graphMin = 1.0f;
        graphUp = 1.0f;
        graphDown = 1.0f;
        startCrd = 1.0f;
        endCrd = 1.0f;

        //DB, 현재 활성화된 버프 테이블 가져오기
        int[] num = {1, 3}; //숫자 테이블을 int형 배열로 잘 가공. '{1, 3}'가 대체되어야 함!!

        for (int i : num) {
            buffs[num[i]].run(); //버프 메서드 순서대로 실행
        }
    }

    Runnable[] buffs;

    public Buff() { //인스턴스 생성이 안된 상태라 생성자 꼼수
        buffs = new Runnable[] {
                this::C500,
                this::lucky,
                this::riskUp
        };
    }

    void C500() { //시작 자산 +500
        int i = 1; //이후에 DB로 들어감
        startCrd += 500;
    }

    void lucky() { //최종 자산 *1.2
        int i = 2;
        endCrd *= 1.2f;
    }

    void riskUp() { //그래프 하강률 +0.2
        int i = 3;
        graphDown += 0.2f;
    }
}