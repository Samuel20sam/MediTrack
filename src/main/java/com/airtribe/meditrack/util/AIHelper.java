package com.airtribe.meditrack.util;

import com.airtribe.meditrack.constants.Constants;
import com.airtribe.meditrack.entity.Appointment;
import com.airtribe.meditrack.entity.Doctor;
import com.airtribe.meditrack.entity.Specialization;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * The "smart assistant": <b>rule-based</b> doctor recommendation from symptoms, and automatic
 * suggestion of free appointment slots. No machine learning and no network call: just keyword rules,
 * so every answer can be explained ("matched: chest pain, breathless").
 *
 * <p><b>How a recommendation works</b></p>
 * <ol>
 *   <li>Each specialization has a list of symptom keywords (built once in the static block).</li>
 *   <li>Keywords are matched as whole words, longest first, so "ear" does not match "heart" or "year",
 *       and "knee pain" is not counted again as "knee".</li>
 *   <li>Each matched keyword scores 1 point. A patient younger than 14 adds 3 points to Pediatrics.</li>
 *   <li>Specializations are ranked by score. If nothing matches, General Medicine is suggested.</li>
 *   <li>Available doctors of the best-ranked specialization that has any are returned, most
 *       experienced first, then cheapest.</li>
 * </ol>
 */
public final class AIHelper {

    /**
     * One ranked specialization and why it was chosen.
     *
     * @param specialization the field
     * @param score          how many keywords matched (plus the child bonus)
     * @param reasons        the matched keywords and other reasons
     */
    public record Recommendation(Specialization specialization, int score, List<String> reasons) {
    }

    /**
     * The full answer for a symptom description.
     *
     * @param ranking  every specialization that scored, best first (never empty)
     * @param chosen   the specialization the doctors were taken from
     * @param doctors  available doctors of that specialization, best first; empty if the clinic has none
     * @param fallback true if the doctors are not from the top-ranked specialization
     */
    public record DoctorSuggestion(List<Recommendation> ranking, Specialization chosen,
                                   List<Doctor> doctors, boolean fallback) {
    }

    /** Keyword patterns per specialization, longest keyword first. Filled by the static block. */
    private static final Map<Specialization, Map<String, Pattern>> KEYWORDS = new EnumMap<>(Specialization.class);

    static {
        add(Specialization.GENERAL_MEDICINE, "fever", "cold", "cough", "fatigue", "tired", "weakness",
                "body ache", "body pain", "flu", "chills");
        add(Specialization.CARDIOLOGY, "chest pain", "chest tightness", "palpitation", "palpitations", "heart",
                "breathless", "breathlessness", "shortness of breath", "blood pressure", "hypertension", "bp");
        add(Specialization.DERMATOLOGY, "rash", "rashes", "itch", "itchy", "itching", "acne", "pimples", "skin",
                "eczema", "hair loss", "dandruff");
        add(Specialization.ORTHOPEDICS, "joint pain", "back pain", "knee", "knee pain", "fracture", "sprain",
                "shoulder", "neck pain", "bone", "arthritis");
        add(Specialization.PEDIATRICS, "child", "baby", "infant", "kid", "vaccination");
        add(Specialization.NEUROLOGY, "headache", "migraine", "dizziness", "dizzy", "seizure", "fits", "numbness",
                "tingling", "memory loss", "fainting");
        add(Specialization.ENT, "ear", "ear pain", "earache", "throat", "sore throat", "sinus", "hearing", "tonsil",
                "tonsils", "nosebleed", "blocked nose");
        add(Specialization.GASTROENTEROLOGY, "stomach", "stomach ache", "abdominal pain", "acidity", "vomiting",
                "nausea", "diarrhea", "diarrhoea", "constipation", "indigestion", "bloating");
    }

    private AIHelper() {
    }

    /** Builds whole-word, case-insensitive patterns, longest keyword first. Only used by the static block. */
    private static void add(Specialization specialization, String... keywords) {
        List<String> sorted = new ArrayList<>(List.of(keywords));
        sorted.sort(Comparator.comparingInt(String::length).reversed());
        Map<String, Pattern> patterns = new LinkedHashMap<>();
        for (String keyword : sorted) {
            patterns.put(keyword, Pattern.compile("\\b" + Pattern.quote(keyword) + "\\b", Pattern.CASE_INSENSITIVE));
        }
        KEYWORDS.put(specialization, patterns);
    }

    /** {@return the keywords of each specialization, for the help screen (unmodifiable)} */
    public static Map<Specialization, List<String>> keywordTable() {
        Map<Specialization, List<String>> table = new EnumMap<>(Specialization.class);
        KEYWORDS.forEach((specialization, patterns) -> table.put(specialization, List.copyOf(patterns.keySet())));
        return Collections.unmodifiableMap(table);
    }

    /**
     * Ranks specializations for a symptom description, without age information.
     *
     * @param symptoms free text, for example "chest pain and breathless on stairs"
     * @return the ranking, best first (never empty)
     */
    public static List<Recommendation> recommendSpecializations(String symptoms) {
        return recommendSpecializations(symptoms, -1);
    }

    /**
     * Ranks specializations for a symptom description. An overload of
     * {@link #recommendSpecializations(String)} that also uses the patient's age.
     *
     * @param symptoms   free text
     * @param patientAge the patient's age, or -1 if unknown
     * @return the ranking, best first (never empty)
     */
    public static List<Recommendation> recommendSpecializations(String symptoms, int patientAge) {
        String text = Validator.validateText(symptoms, "symptoms", Constants.MAX_TEXT_LENGTH).toLowerCase(Locale.ROOT);
        List<Recommendation> ranking = new ArrayList<>();
        for (Map.Entry<Specialization, Map<String, Pattern>> entry : KEYWORDS.entrySet()) {
            List<String> reasons = new ArrayList<>();
            String remaining = text;
            for (Map.Entry<String, Pattern> keyword : entry.getValue().entrySet()) {
                Matcher matcher = keyword.getValue().matcher(remaining);
                if (matcher.find()) {
                    reasons.add(keyword.getKey());
                    remaining = matcher.replaceAll(" ");   // so a shorter keyword cannot match the same words
                }
            }
            int score = reasons.size();
            if (entry.getKey() == Specialization.PEDIATRICS && patientAge >= 0 && patientAge < Constants.CHILD_AGE_LIMIT) {
                score += Constants.CHILD_PEDIATRICS_BONUS;
                reasons.add("patient is under " + Constants.CHILD_AGE_LIMIT);
            }
            if (score > 0) {
                ranking.add(new Recommendation(entry.getKey(), score, List.copyOf(reasons)));
            }
        }
        // Highest score first; on a tie, keep the enum order. List.sort is stable.
        ranking.sort(Comparator.comparingInt(Recommendation::score).reversed());
        if (ranking.isEmpty()) {
            ranking.add(new Recommendation(Specialization.GENERAL_MEDICINE, 0,
                    List.of("no specific symptom matched, so start with a general physician")));
        }
        return Collections.unmodifiableList(ranking);
    }

    /**
     * Recommends doctors for a symptom description.
     *
     * @param symptoms   free text
     * @param patientAge the patient's age, or -1 if unknown
     * @param doctors    all doctors of the clinic
     * @return the ranking and the suggested doctors
     */
    public static DoctorSuggestion suggestDoctors(String symptoms, int patientAge, Collection<Doctor> doctors) {
        List<Recommendation> ranking = recommendSpecializations(symptoms, patientAge);
        boolean fallback = false;
        for (Recommendation recommendation : ranking) {
            List<Doctor> matches = availableDoctors(recommendation.specialization(), doctors);
            if (!matches.isEmpty()) {
                return new DoctorSuggestion(ranking, recommendation.specialization(), matches, fallback);
            }
            fallback = true;
        }
        List<Doctor> general = availableDoctors(Specialization.GENERAL_MEDICINE, doctors);
        return new DoctorSuggestion(ranking, Specialization.GENERAL_MEDICINE, general, true);
    }

    /**
     * Returns the available doctors of one specialization, most experienced first, then cheapest.
     *
     * @param specialization the field
     * @param doctors        all doctors
     * @return the matching doctors, sorted
     */
    public static List<Doctor> availableDoctors(Specialization specialization, Collection<Doctor> doctors) {
        return doctors.stream()
                .filter(Doctor::isAvailable)
                .filter(doctor -> doctor.getSpecialization() == specialization)
                .sorted(Comparator.comparingInt(Doctor::getYearsOfExperience).reversed()
                        .thenComparingDouble(Doctor::getConsultationFee))
                .collect(Collectors.toList());
    }

    /**
     * Suggests the next free slots of a doctor: working days only, inside clinic hours, after
     * {@code now}, not taken by another appointment of that doctor, and at most 90 days ahead.
     *
     * @param doctor       the doctor
     * @param fromDate     the first day to look at (today is used if it is earlier)
     * @param count        how many slots to return
     * @param appointments all appointments (only this doctor's are looked at)
     * @param now          the current time
     * @return up to {@code count} free slot start times, earliest first
     */
    public static List<LocalDateTime> suggestSlots(Doctor doctor, LocalDate fromDate, int count,
                                                   Collection<Appointment> appointments, LocalDateTime now) {
        Validator.requireNonNull(doctor, "doctor");
        Set<LocalDateTime> taken = new HashSet<>();
        for (Appointment appointment : appointments) {
            if (appointment.getDoctor().getId() == doctor.getId() && appointment.getStatus().blocksSlot()) {
                taken.add(appointment.getDateTime());
            }
        }
        LocalDateTime latest = now.plusDays(Constants.MAX_BOOKING_DAYS_AHEAD);
        LocalDate day = fromDate.isBefore(now.toLocalDate()) ? now.toLocalDate() : fromDate;
        List<LocalDateTime> free = new ArrayList<>();
        while (free.size() < count && !day.atStartOfDay().isAfter(latest)) {
            if (DateUtil.isWorkingDay(day)) {
                for (LocalTime slot : DateUtil.dailySlots()) {
                    LocalDateTime start = day.atTime(slot);
                    if (start.isAfter(now) && !start.isAfter(latest) && !taken.contains(start)) {
                        free.add(start);
                        if (free.size() == count) {
                            break;
                        }
                    }
                }
            }
            day = day.plusDays(1);
        }
        return free;
    }
}
