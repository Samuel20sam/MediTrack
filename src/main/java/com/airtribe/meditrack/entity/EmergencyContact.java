package com.airtribe.meditrack.entity;

import com.airtribe.meditrack.util.Validator;

import java.io.Serializable;

/**
 * Who to call in an emergency. It is a <b>mutable</b> object held inside a {@link Patient}, which is
 * exactly why {@link Patient#clone()} must copy it: a shallow copy would share it with the original.
 */
public class EmergencyContact implements Serializable, Cloneable {

    private static final long serialVersionUID = 1L;

    private String name;
    private String relation;
    private String phone;

    /**
     * Creates a contact.
     *
     * @param name     the contact's name
     * @param relation for example "Brother"; may be blank
     * @param phone    a 10-digit mobile number
     */
    public EmergencyContact(String name, String relation, String phone) {
        this.name = Validator.validateName(name, "emergency contact name");
        this.relation = relation == null || relation.isBlank() ? null : Validator.validateText(relation, "relation", 30);
        this.phone = Validator.validatePhone(phone);
    }

    /** {@return the contact's name} */
    public String getName() {
        return name;
    }

    /**
     * Sets the {@code name} value, after validating it.
     *
     * @param name the new name
     */
    public void setName(String name) {
        this.name = Validator.validateName(name, "emergency contact name");
    }

    /** {@return the relation, or {@code null}} */
    public String getRelation() {
        return relation;
    }

    /**
     * Sets the {@code relation} value, after validating it.
     *
     * @param relation the new relation; blank removes it
     */
    public void setRelation(String relation) {
        this.relation = relation == null || relation.isBlank() ? null : Validator.validateText(relation, "relation", 30);
    }

    /** {@return the mobile number} */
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

    /** {@return an independent copy (all fields are Strings, which are immutable)} */
    @Override
    public EmergencyContact clone() {
        try {
            return (EmergencyContact) super.clone();
        } catch (CloneNotSupportedException e) {
            throw new AssertionError("EmergencyContact implements Cloneable", e);
        }
    }

    @Override
    public String toString() {
        return name + (relation == null ? "" : " (" + relation + ")") + ", " + phone;
    }
}
