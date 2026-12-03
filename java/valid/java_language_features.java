public class Main {
    public static void main(String[] args) {
        int quotient = 7 / 2;
        double ratio = 7.0 / 2;
        char initial = 'J';
        String greeting = "Hello, " + initial;
        boolean correct = quotient == 3 && ratio > 3.0;

        System.out.println("Integer division: " + quotient);
        System.out.println("Floating division: " + ratio);
        System.out.println(greeting);
        if (correct) {
            System.out.print("Java subset works");
        } else {
            System.out.print("Unexpected result");
        }
        System.out.println();
    }
}
