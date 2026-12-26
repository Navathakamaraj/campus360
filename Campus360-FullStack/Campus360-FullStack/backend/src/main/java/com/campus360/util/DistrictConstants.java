package com.campus360.util;

import java.util.List;

public final class DistrictConstants {

    public static final List<String> DISTRICTS = List.of(
        "Ariyalur", "Chengalpattu", "Chennai", "Coimbatore", "Cuddalore", "Dharmapuri", "Dindigul", "Erode",
        "Kallakurichi", "Kancheepuram", "Kanniyakumari", "Karur", "Krishnagiri", "Madurai", "Mayiladuthurai",
        "Nagapattinam", "Namakkal", "Nilgiris", "Perambalur", "Pudukkottai", "Ramanathapuram", "Ranipet",
        "Salem", "Sivagangai", "Tenkasi", "Thanjavur", "Theni", "Thoothukudi", "Tiruchirappalli",
        "Tirunelveli", "Tirupathur", "Tiruppur", "Tiruvallur", "Tiruvannamalai", "Tiruvarur", "Vellore",
        "Viluppuram", "Virudhunagar"
    );

    public static final List<String> COURSE_DEPARTMENTS = List.of(
        "Arts and Science", "Engineering", "Nursing"
    );

    public static final List<String> REFERRAL_SOURCES = List.of(
        "School", "Maatram student", "Maatram alumni", "Core team member",
        "Instagram", "Facebook", "WhatsApp/online platform", "Other"
    );

    private DistrictConstants() {}
}
