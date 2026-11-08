package Store;

//메인 로딩 클래스. 버프 목록, 아이템 목록, 상점 관련 DB 로드

public class StoreLoad {
    Buff buff = new Buff();

    public void buffLoad() {
        buff.graphMax = 1.0f; //계수 초기화
        buff.graphMin = 1.0f;
        buff.graphUp = 1.0f;
        buff.graphDown = 1.0f;
        buff.startCrd = 1.0f;
        buff.endCrd = 1.0f;

        //DB, 현재 활성화된 버프 테이블 가져오기
        int[] num = {1, 3}; //숫자 테이블을 int형 배열로 잘 가공. '{1, 3}'가 대체되어야 함!!

        for (int i : num) {
            buff.bufflist[num[i]].run(); //버프 메서드 순서대로 실행하여 계수 변경
        }
    }

}


