public class Admin extends User {

    private String username;

    public Admin(int adminId, String username, String fullName) {
        super(adminId, fullName);
        this.username = username;
    }

    public int getAdminId() {
        return getUserId();
    }

    public String getUsername() {
        return username;
    }

    @Override
    public String getRole() {
        return "Admin";
    }
}