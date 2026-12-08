package com.example.domain.calculations

import com.example.domain.models.Passenger
import com.example.domain.models.Vehicle

data class VehicleOccupancy(
    val vehicleId: String,
    val vehicleName: String,
    val capacity: Int,
    val assignedPassengers: List<Passenger>,
    val remainingSeats: Int,
    val isOverCapacity: Boolean
)

data class PassengerAllocationSummary(
    val expectedTravellerCount: Int,
    val totalNamedPassengers: Int,
    val totalVehicles: Int,
    val vehicleOccupancies: List<VehicleOccupancy>,
    val unassignedPassengers: List<Passenger>,
    val warnings: List<String>,
    val isCompleteAndValid: Boolean
)

object PassengerAllocator {

    fun evaluate(
        expectedTravellerCount: Int,
        vehicles: List<Vehicle>,
        passengers: List<Passenger>
    ): PassengerAllocationSummary {
        val warnings = mutableListOf<String>()
        val validVehicleIds = vehicles.map { it.id }.toSet()

        val occupancies = vehicles.map { vehicle ->
            val assigned = passengers.filter { it.assignedVehicleId == vehicle.id }
            val remaining = vehicle.passengerCapacity - assigned.size
            val over = assigned.size > vehicle.passengerCapacity
            if (over) {
                warnings.add(
                    "${vehicle.displayName} has ${assigned.size} passengers assigned (capacity: ${vehicle.passengerCapacity})."
                )
            }
            VehicleOccupancy(
                vehicleId = vehicle.id,
                vehicleName = vehicle.displayName,
                capacity = vehicle.passengerCapacity,
                assignedPassengers = assigned,
                remainingSeats = remaining,
                isOverCapacity = over
            )
        }

        val unassigned = passengers.filter {
            it.assignedVehicleId.isNullOrBlank() || it.assignedVehicleId !in validVehicleIds
        }

        if (unassigned.isNotEmpty()) {
            warnings.add("${unassigned.size} traveller(s) are not assigned to any vehicle.")
        }

        val totalCapacity = vehicles.sumOf { it.passengerCapacity }
        if (vehicles.isNotEmpty() && totalCapacity < expectedTravellerCount) {
            warnings.add("Total vehicle capacity ($totalCapacity) is less than trip traveller count ($expectedTravellerCount).")
        }

        if (passengers.size != expectedTravellerCount) {
            warnings.add(
                "Named passengers (${passengers.size}) do not match total trip travellers ($expectedTravellerCount)."
            )
        }

        val complete = warnings.isEmpty() && vehicles.isNotEmpty() && passengers.size == expectedTravellerCount

        return PassengerAllocationSummary(
            expectedTravellerCount = expectedTravellerCount,
            totalNamedPassengers = passengers.size,
            totalVehicles = vehicles.size,
            vehicleOccupancies = occupancies,
            unassignedPassengers = unassigned,
            warnings = warnings,
            isCompleteAndValid = complete
        )
    }
}
