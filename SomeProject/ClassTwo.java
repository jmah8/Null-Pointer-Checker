 public class AnotherClass {
      Integer x;
      Integer y;

      public AnotherClass(){
        y = 1;
      }

      public void doSomething(String z) {
        Integer a = someOtherMethod(x);
        if (x > 1) {
            a = x + 1;
            for (int i = 1; i < 2; i++) {
                a = 1;
                if (a == null) {
                    a = x;
                } else {
                    if (a == 5) {
                        a = null;
                    }
                }
            }
        }
        x = a * y;
      }
  }