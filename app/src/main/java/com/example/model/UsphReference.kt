package com.example.model

data class UsphReference(
    val number: Int,
    val description: String,
    val pointValue: Int,
)

object UsphReferences {
    val all: List<UsphReference> = listOf(
        UsphReference(0, "Internal Policy (Global HESS)", 0),
        UsphReference(1, "Disease Reporting", 4),
        UsphReference(2, "Medical logs maintain", 1),
        UsphReference(3, "Bunkering/Production Source, Halogen residual", 5),
        UsphReference(4, "Distribution system halogen residual", 5),
        UsphReference(5, "Distribution system halogen analyzer calibrated", 2),
        UsphReference(6, "Halogen analyzer chart recorder maintenance, operation, records, micro sampling record", 2),
        UsphReference(7, "System protection Cross connections, backflow; Disinfection", 3),
        UsphReference(8, "Filling hoses, caps, connections, procedures; Sampling records, valves; System constructed, maintenance", 1),
        UsphReference(9, "RWF halogen residuals", 3),
        UsphReference(10, "RWF maintenance, Safety equipment", 2),
        UsphReference(11, "Food handler's infections, communicable diseases", 5),
        UsphReference(12, "Hand washing; Hygiene practices", 4),
        UsphReference(13, "Management, Knowledge, monitoring", 3),
        UsphReference(14, "Outer clothing clean; Jewelry, Hair, Hand sanitizers", 1),
        UsphReference(15, "Food source, sound condition; Food re-service", 5),
        UsphReference(16, "PHF Temperature", 5),
        UsphReference(17, "Temperature practices, thawing", 2),
        UsphReference(18, "Cross-contamination", 3),
        UsphReference(19, "Food protection; original container, labeling, in-use food dispensing, preparation utensils", 2),
        UsphReference(20, "PHF Temperature maintenance facility, Food contact surfaces; TMD's", 2),
        UsphReference(21, "Nonfood contact surfaces; Ambient TMD's", 1),
        UsphReference(22, "Ware washing facilities; TMD's, Test kit", 2),
        UsphReference(23, "Prewash, wash, rinse solution", 2),
        UsphReference(24, "Sanitizing rinse", 3),
        UsphReference(25, "Wiping clothes, Chef's towel", 1),
        UsphReference(26, "Food contact surfaces equipment/ utensils clean, safe material", 3),
        UsphReference(27, "Equipment utensils Nonfood contact surfaces", 1),
        UsphReference(28, "Equipment/ linen/ utensils/ single service storage, handling dispensing cleaning frequency", 2),
        UsphReference(29, "Facilities convenient, accessible design installation", 3),
        UsphReference(30, "Hand cleanser, Sanitizing towel, waste receptacle, hand washing signs", 1),
        UsphReference(31, "Toxic items", 3),
        UsphReference(32, "Solid waste containers", 1),
        UsphReference(33, "Decks, bulkhead, deckhead", 1),
        UsphReference(34, "Plumbing fixtures/ supply line/ drain line/drain", 1),
        UsphReference(35, "Liquid waste disposal", 2),
        UsphReference(36, "Lighting", 1),
        UsphReference(37, "Rooms/ Equipment venting", 1),
        UsphReference(38, "Unnecessary articles, cleaning equipment; unauthorized personal", 1),
        UsphReference(39, "IPM program effective; Approved pesticide application", 3),
        UsphReference(40, "IPM procedure; Outer opening protection", 1),
        UsphReference(41, "Housekeeping", 2),
        UsphReference(42, "Child activity center", 1),
        UsphReference(43, "Ventilation", 1),
        UsphReference(44, "Person in charge; knowledge", 2),
    )

    fun byNumber(number: Int): UsphReference {
        return all.getOrElse(number) { all.first() }
    }
}
