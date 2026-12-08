package com.example.domain.models

enum class TripType(val label: String) {
    ROAD_TRIP("Road Trip"),
    BIKE_TRIP("Bike Trip"),
    CAR_TRIP("Car Trip"),
    FAMILY_TRIP("Family Trip"),
    SOLO_TRIP("Solo Trip"),
    GROUP_TRIP("Group Trip"),
    CUSTOM("Custom Trip");

    companion object {
        fun fromRaw(raw: String?): TripType =
            entries.firstOrNull { it.name == raw } ?: ROAD_TRIP
    }
}

enum class TripStatus(val label: String) {
    DRAFT("Draft"),
    UPCOMING("Upcoming"),
    ACTIVE("Active"),
    COMPLETED("Completed");

    companion object {
        fun fromRaw(raw: String?): TripStatus =
            entries.firstOrNull { it.name == raw } ?: UPCOMING
    }
}

enum class VehicleCategory(val label: String, val defaultEfficiency: Double, val defaultCapacity: Int) {
    MOTORCYCLE("Motorcycle", 45.0, 2),
    SCOOTER("Scooter", 42.0, 2),
    CAR("Car", 15.0, 5),
    SUV("SUV", 14.0, 7),
    VAN("Van", 12.0, 10),
    BUS("Bus", 6.0, 32),
    OTHER("Other Custom", 15.0, 4);

    companion object {
        fun fromRaw(raw: String?): VehicleCategory =
            entries.firstOrNull { it.name == raw } ?: CAR
    }
}

enum class FuelType(val label: String, val unitLabel: String, val efficiencyUnit: String) {
    PETROL("Petrol", "L", "km/L"),
    DIESEL("Diesel", "L", "km/L"),
    CNG("CNG", "kg", "km/kg"),
    ELECTRIC("Electric", "kWh", "km/kWh"),
    OTHER("Other", "unit", "km/unit");

    companion object {
        fun fromRaw(raw: String?): FuelType =
            entries.firstOrNull { it.name == raw } ?: PETROL
    }
}

enum class ExpenseCategory(val label: String) {
    FUEL("Fuel"),
    ACCOMMODATION("Accommodation"),
    FOOD("Food"),
    TOLL("Toll"),
    PARKING("Parking"),
    ACTIVITY_FEES("Activity Fees"),
    ENTRY_TICKETS("Entry Tickets"),
    TRANSPORTATION("Transportation"),
    SHOPPING("Shopping"),
    EQUIPMENT("Equipment"),
    EMERGENCY("Emergency"),
    OTHER("Other");

    companion object {
        fun fromRaw(raw: String?): ExpenseCategory =
            entries.firstOrNull { it.name == raw } ?: OTHER
    }
}

enum class SplitMethod(val label: String) {
    EQUAL("Equal Split"),
    CUSTOM("Custom Amounts"),
    SELECTED_MEMBERS("Selected Members"),
    PERSONAL("Personal Expense");

    companion object {
        fun fromRaw(raw: String?): SplitMethod =
            entries.firstOrNull { it.name == raw } ?: EQUAL
    }
}

enum class DiscoveryCategory(val label: String, val defaultRadiusMeters: Int) {
    STAYS("Stays", 5000),
    ATTRACTIONS("Attractions", 10000),
    RESTAURANTS("Restaurants", 5000),
    ACTIVITIES("Activities", 15000),
    FUEL("Fuel", 5000);

    companion object {
        fun fromRaw(raw: String?): DiscoveryCategory =
            entries.firstOrNull { it.name == raw } ?: STAYS
    }
}

enum class GroupRole(val label: String) {
    CREATOR("Creator"),
    MEMBER("Member");

    companion object {
        fun fromRaw(raw: String?): GroupRole =
            entries.firstOrNull { it.name == raw } ?: MEMBER
    }
}

enum class SyncState(val label: String) {
    SYNCED("Synced"),
    PENDING("Pending Sync"),
    LOCAL_ONLY("Local Only"),
    OFFLINE("Offline")
}

enum class CurrencyOption(val code: String, val symbol: String, val displayName: String) {
    INR("INR", "₹", "Indian Rupee (₹)"),
    USD("USD", "$", "US Dollar ($)"),
    EUR("EUR", "€", "Euro (€)"),
    GBP("GBP", "£", "British Pound (£)"),
    AED("AED", "AED ", "UAE Dirham (AED)"),
    SGD("SGD", "S$", "Singapore Dollar (S$)"),
    THB("THB", "฿", "Thai Baht (฿)");

    companion object {
        fun fromCode(code: String?): CurrencyOption =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: INR
    }
}
