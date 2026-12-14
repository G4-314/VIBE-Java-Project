public abstract class User implements UserOperations {

    private int userId;
    private String fullName;

    public User(int userId, String fullName) {
        this.userId = userId;
        this.fullName = fullName;
    }

    public int getUserId() {
        return userId;
    }

    public String getFullName() {
        return fullName;
    }
    public void showWelcome() {
    System.out.println("Welcome, " + getFullName());
    System.out.println("Role: " + getRole());
}

    public abstract String getRole();
}