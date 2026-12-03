public class Main {
    public static void main(String[] args) {
        int sum = 0;
        for (int i = 1; i <= 5; i++) {
            sum = sum + i;
        }
        char initial = 'J';
        boolean active = true;
        System.out.println("Sum from 1 to 5: " + sum);
        System.out.println("Initial: " + initial);
        System.out.println(active);
    }
}
