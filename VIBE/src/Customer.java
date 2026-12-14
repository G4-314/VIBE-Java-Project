public class Customer extends User {

    private String email;
    private String phone;

    public Customer(int customerId, String fullName,
                    String email, String phone) {

        super(customerId, fullName);
        this.email = email;
        this.phone = phone;
    }

    public int getCustomerId() {
        return getUserId();
    }

    public String getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
    }

    @Override
    public String getRole() {
        return "Customer";
    }
}