package com.example

import com.example.domain.calculations.BudgetCalculator
import com.example.domain.calculations.ExpenseSplitter
import com.example.domain.calculations.FuelCalculator
import com.example.domain.calculations.PassengerAllocator
import com.example.domain.models.Accommodation
import com.example.domain.models.Destination
import com.example.domain.models.Expense
import com.example.domain.models.ExpenseCategory
import com.example.domain.models.FuelType
import com.example.domain.models.ItineraryItem
import com.example.domain.models.Passenger
import com.example.domain.models.RouteLeg
import com.example.domain.models.SplitMethod
import com.example.domain.models.Trip
import com.example.domain.models.Vehicle
import com.example.domain.models.VehicleCategory
import com.example.utils.CurrencyFormatter
import com.example.utils.DateUtils
import com.example.utils.Validators
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalculationEnginesTest {

    // ---------------------------------------------------------
    // 1. FUEL & ELECTRIC VEHICLE CALCULATIONS
    // ---------------------------------------------------------

    @Test
    fun `petrol fuel calculation computes exact litres, cost, and cost per km`() {
        val car = Vehicle(
            id = "v1",
            tripId = "t1",
            displayName = "Honda City",
            category = VehicleCategory.CAR,
            fuelType = FuelType.PETROL,
            efficiencyKmPerUnit = 15.0,
            fuelPriceMinorPerUnit = 10500L, // ₹105.00 / L
            passengerCapacity = 5
        )
        val legs = listOf(
            RouteLeg(tripId = "t1", fromName = "Kochi", toName = "Munnar", distanceKm = 150.0, isReturnLeg = false),
            RouteLeg(tripId = "t1", fromName = "Munnar", toName = "Kochi", distanceKm = 150.0, isReturnLeg = true)
        )

        val result = FuelCalculator.calculateForVehicle(car, legs, emptyList())

        assertTrue(result.hasValidCalculation)
        assertEquals(300.0, result.totalDistanceKm, 0.001)
        assertEquals(20.0, result.fuelRequiredUnits!!, 0.001)
        assertEquals(210000L, result.estimatedFuelCostMinor) // ₹2,100.00
        assertEquals(700L, result.costPerKmMinor) // ₹7.00 / km
        assertTrue(result.warnings.isEmpty())
    }

    @Test
    fun `electric vehicle energy calculation computes kWh and charging cost`() {
        val ev = Vehicle(
            id = "ev1",
            tripId = "t1",
            displayName = "Tata Nexon EV",
            category = VehicleCategory.CAR,
            fuelType = FuelType.ELECTRIC,
            efficiencyKmPerUnit = 6.5, // km / kWh
            fuelPriceMinorPerUnit = 1800L, // ₹18.00 / kWh
            passengerCapacity = 5
        )
        val legs = listOf(
            RouteLeg(tripId = "t1", fromName = "Bengaluru", toName = "Mysuru", distanceKm = 130.0, isReturnLeg = false)
        )

        val result = FuelCalculator.calculateForVehicle(ev, legs, emptyList())

        assertTrue(result.hasValidCalculation)
        assertEquals(130.0, result.totalDistanceKm, 0.001)
        assertEquals(20.0, result.fuelRequiredUnits!!, 0.001) // 20 kWh
        assertEquals(36000L, result.estimatedFuelCostMinor) // ₹360.00
    }

    @Test
    fun `round trip uses actual return leg distance and never blindly doubles outbound`() {
        val bike = Vehicle(
            id = "b1",
            tripId = "t1",
            displayName = "Himalayan 450",
            category = VehicleCategory.MOTORCYCLE,
            fuelType = FuelType.PETROL,
            efficiencyKmPerUnit = 30.0,
            fuelPriceMinorPerUnit = 10000L, // ₹100 / L
            passengerCapacity = 2
        )
        // Outbound = 180 km via highway, actual return = 120 km via scenic shortcut (total 300 km, NOT 360 km)
        val legs = listOf(
            RouteLeg(tripId = "t1", fromName = "Pune", toName = "Mahabaleshwar", distanceKm = 180.0, isReturnLeg = false),
            RouteLeg(tripId = "t1", fromName = "Mahabaleshwar", toName = "Pune", distanceKm = 120.0, isReturnLeg = true)
        )

        val result = FuelCalculator.calculateForVehicle(bike, legs, emptyList())
        assertEquals(180.0, result.commonRouteDistanceKm, 0.001)
        assertEquals(120.0, result.returnDistanceKm, 0.001)
        assertEquals(300.0, result.totalDistanceKm, 0.001)
        assertEquals(10.0, result.fuelRequiredUnits!!, 0.001)
        assertEquals(100000L, result.estimatedFuelCostMinor) // ₹1,000.00
    }

    @Test
    fun `multi vehicle starting locations compute independent approach, shared, and group totals`() {
        val v1 = Vehicle(
            id = "v1",
            tripId = "t1",
            displayName = "Car A (Thrissur)",
            fuelType = FuelType.DIESEL,
            efficiencyKmPerUnit = 20.0,
            fuelPriceMinorPerUnit = 9500L, // ₹95 / L
            individualApproachDistanceKm = 60.0,
            individualReturnDistanceKm = 140.0
        )
        val v2 = Vehicle(
            id = "v2",
            tripId = "t1",
            displayName = "Bike B (Ernakulam)",
            fuelType = FuelType.PETROL,
            efficiencyKmPerUnit = 40.0,
            fuelPriceMinorPerUnit = 10500L, // ₹105 / L
            individualApproachDistanceKm = 20.0,
            individualReturnDistanceKm = 100.0
        )
        val sharedLegs = listOf(
            RouteLeg(tripId = "t1", vehicleId = null, fromName = "Meeting Point", toName = "Munnar", distanceKm = 100.0, isReturnLeg = false)
        )

        val summary = FuelCalculator.calculateGroupFuel(listOf(v1, v2), sharedLegs)

        // Car A: 60 + 100 + 140 = 300 km -> 15 L diesel -> ₹1,425.00 (142500)
        // Bike B: 20 + 100 + 100 = 220 km -> 5.5 L petrol -> ₹577.50 (57750)
        assertEquals(2, summary.vehicleCalculations.size)
        assertEquals(300.0, summary.vehicleCalculations[0].totalDistanceKm, 0.001)
        assertEquals(142500L, summary.vehicleCalculations[0].estimatedFuelCostMinor)
        assertEquals(220.0, summary.vehicleCalculations[1].totalDistanceKm, 0.001)
        assertEquals(57750L, summary.vehicleCalculations[1].estimatedFuelCostMinor)
        assertEquals(520.0, summary.totalTripDistanceKm, 0.001)
        assertEquals(200250L, summary.totalEstimatedFuelCostMinor)
        assertEquals(15.0, summary.totalFuelUnitsByType[FuelType.DIESEL]!!, 0.001)
        assertEquals(5.5, summary.totalFuelUnitsByType[FuelType.PETROL]!!, 0.001)
    }

    @Test
    fun `missing distance or invalid efficiency returns warnings without fabricating costs`() {
        val car = Vehicle(
            id = "v1",
            tripId = "t1",
            displayName = "No Distance Car",
            fuelType = FuelType.CNG,
            efficiencyKmPerUnit = 0.0,
            fuelPriceMinorPerUnit = 0L
        )
        val result = FuelCalculator.calculateForVehicle(car, emptyList(), emptyList())
        assertFalse(result.hasValidCalculation)
        assertNull(result.fuelRequiredUnits)
        assertNull(result.estimatedFuelCostMinor)
        assertEquals(3, result.warnings.size)
    }

    // ---------------------------------------------------------
    // 2. ACCOMMODATION, FOOD & TOTAL BUDGET CALCULATIONS
    // ---------------------------------------------------------

    @Test
    fun `accommodation calculation multiplies rate by nights and rooms and safely ignores null prices`() {
        val stays = listOf(
            Accommodation(propertyName = "Hilltop Resort", numberOfNights = 2, numberOfRooms = 2, nightlyRateMinor = 350000L), // ₹14,000
            Accommodation(propertyName = "Unpriced Homestay", numberOfNights = 3, numberOfRooms = 1, nightlyRateMinor = null)   // ₹0
        )
        assertEquals(1400000L, BudgetCalculator.calculateAccommodationExpense(stays))
    }

    @Test
    fun `food budget multiplies daily per person by travellers and days`() {
        val food = BudgetCalculator.calculateFoodBudget(
            dailyFoodPerPersonMinor = 80000L, // ₹800/day
            travellerCount = 4,
            numberOfDays = 3
        )
        assertEquals(960000L, food) // ₹9,600
        assertEquals(0L, BudgetCalculator.calculateFoodBudget(80000L, 0, 3))
    }

    @Test
    fun `total trip budget aggregates fuel, stays, food, activities, other expenses, and per-person cost`() {
        val trip = Trip(
            id = "t1",
            name = "Wayanad Escape",
            numberOfDays = 3,
            travellerCount = 4,
            dailyFoodBudgetPerPersonMinor = 75000L // ₹750 * 4 * 3 = ₹9,000 (900000)
        )
        val vehicles = listOf(
            Vehicle(id = "v1", tripId = "t1", displayName = "Innova", fuelType = FuelType.DIESEL, efficiencyKmPerUnit = 12.0, fuelPriceMinorPerUnit = 9600L)
        )
        val legs = listOf(
            RouteLeg(tripId = "t1", fromName = "Kochi", toName = "Wayanad", distanceKm = 240.0, isReturnLeg = false),
            RouteLeg(tripId = "t1", fromName = "Wayanad", toName = "Kochi", distanceKm = 240.0, isReturnLeg = true)
        ) // 480 km / 12 = 40 L * ₹96 = ₹3,840 (384000)
        val stays = listOf(
            Accommodation(tripId = "t1", propertyName = "Forest Villa", numberOfNights = 2, numberOfRooms = 2, nightlyRateMinor = 250000L) // ₹10,000 (1000000)
        )
        val itinerary = listOf(
            ItineraryItem(tripId = "t1", dayNumber = 1, visitLocation = "Edakkal Caves", activityFeeMinor = 16000L) // ₹160
        )
        val expenses = listOf(
            Expense(tripId = "t1", description = "FASTag Tolls", category = ExpenseCategory.TOLL, amountMinor = 100000L) // ₹1,000
        )

        val summary = BudgetCalculator.calculateTripBudget(trip, vehicles, legs, stays, itinerary, expenses)

        assertEquals(384000L, summary.estimatedFuelMinor)
        assertEquals(1000000L, summary.estimatedAccommodationMinor)
        assertEquals(900000L, summary.estimatedFoodMinor)
        assertEquals(16000L, summary.estimatedActivitiesMinor)
        // Total est = 384000 + 1000000 + 900000 + 16000 + 100000 = 2400000 (₹24,000)
        assertEquals(2400000L, summary.totalEstimatedCostMinor)
        assertEquals(100000L, summary.totalActualExpenseMinor)
        assertEquals(2300000L, summary.remainingBudgetMinor)
        assertEquals(600000L, summary.costPerPersonEstimatedMinor) // ₹6,000 / person
        assertEquals(25000L, summary.costPerPersonActualMinor)
        assertNotNull(summary.costPerKmEstimatedMinor)
        assertEquals(5000L, summary.costPerKmEstimatedMinor) // ₹24,000 / 480 km = ₹50.00/km
    }

    // ---------------------------------------------------------
    // 3. EXPENSE SPLITTING & MINIMUM-TRANSFER SETTLEMENTS
    // ---------------------------------------------------------

    @Test
    fun `equal split distributes remainder paise exactly so sum equals total`() {
        val members = listOf("u1" to "Aarav", "u2" to "Diya", "u3" to "Kabir")
        // ₹100.00 = 10000 paise divided by 3 -> 3334, 3333, 3333
        val shares = ExpenseSplitter.splitEqually("e1", "t1", 10000L, members)
        assertEquals(3, shares.size)
        assertEquals(3334L, shares[0].shareAmountMinor)
        assertEquals(3333L, shares[1].shareAmountMinor)
        assertEquals(3333L, shares[2].shareAmountMinor)
        assertEquals(10000L, shares.sumOf { it.shareAmountMinor })
    }

    @Test
    fun `custom split validates exact total match and rejects mismatch`() {
        val valid = ExpenseSplitter.splitCustom(
            expenseId = "e1",
            tripId = "t1",
            totalAmountMinor = 50000L,
            customShares = listOf(
                Triple("u1", "Aarav", 30000L),
                Triple("u2", "Diya", 20000L)
            )
        )
        assertTrue(valid.isSuccess)
        assertEquals(50000L, valid.getOrThrow().sumOf { it.shareAmountMinor })

        val invalid = ExpenseSplitter.splitCustom(
            expenseId = "e1",
            tripId = "t1",
            totalAmountMinor = 50000L,
            customShares = listOf(
                Triple("u1", "Aarav", 30000L),
                Triple("u2", "Diya", 15000L)
            )
        )
        assertTrue(invalid.isFailure)
    }

    @Test
    fun `group balances exclude personal expenses and compute minimum settlement transfers`() {
        val members = listOf("u1" to "Aarav", "u2" to "Diya", "u3" to "Kabir")
        // Expense 1: Aarav pays ₹3,000 equally among 3 (each owes ₹1,000)
        val e1 = Expense(id = "e1", tripId = "t1", description = "Hotel", amountMinor = 300000L, payerId = "u1", payerName = "Aarav", splitMethod = SplitMethod.EQUAL, isShared = true)
        val p1 = ExpenseSplitter.splitEqually("e1", "t1", 300000L, members)
        // Expense 2: Diya pays ₹600 split between Diya & Kabir only (₹300 each)
        val e2 = Expense(id = "e2", tripId = "t1", description = "Kayaking", amountMinor = 60000L, payerId = "u2", payerName = "Diya", splitMethod = SplitMethod.SELECTED_MEMBERS, isShared = true)
        val p2 = ExpenseSplitter.splitEqually("e2", "t1", 60000L, listOf("u2" to "Diya", "u3" to "Kabir"))
        // Expense 3: Personal souvenir by Kabir (excluded from shared split)
        val e3 = Expense(id = "e3", tripId = "t1", description = "Souvenir", amountMinor = 50000L, payerId = "u3", payerName = "Kabir", splitMethod = SplitMethod.PERSONAL, isShared = false)

        val summary = ExpenseSplitter.calculateGroupBalances(listOf(e1, e2, e3), p1 + p2, members)

        assertEquals(360000L, summary.totalGroupExpenseMinor)
        assertEquals(50000L, summary.totalPersonalExpenseMinor)

        // Balances:
        // Aarav: paid 300000, share 100000 -> +200000
        // Diya: paid 60000, share 130000 -> -70000
        // Kabir: paid 0, share 130000 -> -130000
        val aarav = summary.memberBalances.first { it.participantId == "u1" }
        val diya = summary.memberBalances.first { it.participantId == "u2" }
        val kabir = summary.memberBalances.first { it.participantId == "u3" }
        assertEquals(200000L, aarav.netBalanceMinor)
        assertEquals(-70000L, diya.netBalanceMinor)
        assertEquals(-130000L, kabir.netBalanceMinor)

        // Minimum transfers: Kabir -> Aarav (₹1,300), Diya -> Aarav (₹700)
        assertEquals(2, summary.suggestedTransfers.size)
        assertEquals(200000L, summary.suggestedTransfers.sumOf { it.amountMinor })
        assertTrue(summary.suggestedTransfers.all { it.toParticipantId == "u1" })
    }

    // ---------------------------------------------------------
    // 4. PASSENGER ALLOCATION
    // ---------------------------------------------------------

    @Test
    fun `passenger allocator flags over capacity and unassigned travellers accurately`() {
        val bike = Vehicle(id = "v1", displayName = "Bullet 350", passengerCapacity = 2)
        val passengers = listOf(
            Passenger(id = "p1", name = "Aarav", assignedVehicleId = "v1"),
            Passenger(id = "p2", name = "Diya", assignedVehicleId = "v1"),
            Passenger(id = "p3", name = "Kabir", assignedVehicleId = "v1"), // Over capacity!
            Passenger(id = "p4", name = "Meera", assignedVehicleId = null)  // Unassigned!
        )

        val summary = PassengerAllocator.evaluate(expectedTravellerCount = 4, vehicles = listOf(bike), passengers = passengers)

        assertFalse(summary.isCompleteAndValid)
        assertTrue(summary.vehicleOccupancies.first().isOverCapacity)
        assertEquals(-1, summary.vehicleOccupancies.first().remainingSeats)
        assertEquals(1, summary.unassignedPassengers.size)
        assertTrue(summary.warnings.any { it.contains("capacity") })
        assertTrue(summary.warnings.any { it.contains("not assigned") })
    }

    @Test
    fun `passenger allocator passes when all travellers fit cleanly`() {
        val car = Vehicle(id = "v1", displayName = "Swift", passengerCapacity = 4)
        val passengers = listOf(
            Passenger(id = "p1", name = "Aarav", assignedVehicleId = "v1"),
            Passenger(id = "p2", name = "Diya", assignedVehicleId = "v1")
        )
        val summary = PassengerAllocator.evaluate(expectedTravellerCount = 2, vehicles = listOf(car), passengers = passengers)
        assertTrue(summary.isCompleteAndValid)
        assertEquals(2, summary.vehicleOccupancies.first().remainingSeats)
        assertTrue(summary.warnings.isEmpty())
    }

    // ---------------------------------------------------------
    // 5. CURRENCY FORMATTER, DATES & VALIDATORS
    // ---------------------------------------------------------

    @Test
    fun `currency formatter formats Indian rupee grouping and parses decimals accurately`() {
        assertEquals("₹1,25,000", CurrencyFormatter.format(12500000L, "INR"))
        assertEquals("₹1,050.50", CurrencyFormatter.format(105050L, "INR"))
        assertEquals("-₹500", CurrencyFormatter.format(-50000L, "INR"))
        assertEquals("$1,250.75", CurrencyFormatter.format(125075L, "USD"))
        assertEquals(10550L, CurrencyFormatter.parseToMinorUnits("105.50"))
        assertNull(CurrencyFormatter.parseToMinorUnits("-10"))
    }

    @Test
    fun `validators catch invalid dates, duplicate destinations, and allow incomplete drafts`() {
        assertFalse(Validators.validateTripBasics("A", 100L, 102L, 2).isValid)
        assertFalse(Validators.validateTripBasics("Goa Trip", 105L, 100L, 2).isValid)
        assertTrue(Validators.validateTripBasics("Goa Draft", 0L, 0L, 2, allowDraft = true).isValid)
        assertEquals(3, DateUtils.calculateDaysInclusive(100L, 102L))

        val dups = Validators.detectDuplicateDestinations(
            listOf(
                Destination(name = "Munnar"),
                Destination(name = "Thekkady"),
                Destination(name = "munnar")
            )
        )
        assertEquals(listOf("munnar"), dups)
    }
}
