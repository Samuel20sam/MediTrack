package com.airtribe.meditrack.entity;

import com.airtribe.meditrack.interfaces.Searchable;
import com.airtribe.meditrack.util.Validator;

import java.util.ArrayList;
import java.util.List;

/**
 * A person known to the clinic. {@link Doctor} and {@link Patient} inherit from it.
 *
 * <p><b>Encapsulation:</b> every field is {@code private}. Other classes read them through getters and
 * change them only through setters, and every setter runs the shared rules in {@link Validator}, so a
 * person can never hold an invalid name, age or phone number.</p>
 *
 * <p><b>Constructor chaining:</b> the short constructor calls the long one with {@code this(...)}, and the
 * long one calls {@link MedicalEntity} with {@code super(id)}.</p>
 */
public abstract class Person extends MedicalEntity implements Searchable {

    private static final long serialVersionUID = 1L;

    private String name;
    private int age;
    private String phone;
    private String email;

    /**
     * Creates a person without an email address.
     *
     * @param id    a positive ID
     * @param name  the full name
     * @param age   the age in years
     * @param phone a 10-digit mobile number
     */
    protected Person(int id, String name, int age, String phone) {
        this(id, name, age, phone, null);
    }

    /**
     * Creates a person.
     *
     * @param id    a positive ID
     * @param name  the full name
     * @param age   the age in years
     * @param phone a 10-digit mobile number
     * @param email an email address, or {@code null}
     */
    protected Person(int id, String name, int age, String phone, String email) {
        super(id);
        this.name = Validator.validateName(name, "name");
        this.age = Validator.validateAge(age);
        this.phone = Validator.validatePhone(phone);
        this.email = Validator.validateEmail(email);
    }

    /** {@return the full name} */
    public String getName() {
        return name;
    }

    /**
     * Sets the {@code name} value, after validating it.
     *
     * @param name the new full name
     */
    public void setName(String name) {
        this.name = Validator.validateName(name, "name");
    }

    /** {@return the age in years} */
    public int getAge() {
        return age;
    }

    /**
     * Sets the {@code age} value, after validating it.
     *
     * @param age the new age in years
     */
    public void setAge(int age) {
        this.age = Validator.validateAge(age);
    }

    /** {@return the 10-digit mobile number} */
    public String getPhone() {
        return phone;
    }

    /**
     * Sets the {@code phone} value, after validating it.
     *
     * @param phone the new mobile number
     */
    public void setPhone(String phone) {
        this.phone = Validator.validatePhone(phone);
    }

    /** {@return the email address, or {@code null}} */
    public String getEmail() {
        return email;
    }

    /**
     * Sets the {@code email} value, after validating it.
     *
     * @param email the new email address; blank or {@code null} removes it
     */
    public void setEmail(String email) {
        this.email = Validator.validateEmail(email);
    }

    /**
     * The role of this person. Each subclass overrides it, and the JVM picks the right version at run
     * time even when the variable's type is {@code Person} (dynamic dispatch).
     *
     * @return "Doctor" or "Patient"
     */
    public abstract String getRole();

    /**
     * The name as shown in lists. {@link Doctor} overrides it to add "Dr.".
     *
     * @return the display name
     */
    public String getDisplayName() {
        return name;
    }

    @Override
    public List<String> getSearchableFields() {
        List<String> fields = new ArrayList<>();
        fields.add(name);
        fields.add(phone);
        fields.add(email);
        return fields;
    }

    @Override
    public String getSummary() {
        return String.format("%-6s %-22s %3d yrs  %s", getDisplayId(), getDisplayName(), age, phone);
    }
}
