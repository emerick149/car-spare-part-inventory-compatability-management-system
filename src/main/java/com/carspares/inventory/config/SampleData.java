package com.carspares.inventory.config;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.carspares.inventory.model.SparePart;
import com.carspares.inventory.model.VehicleCompatibility;
import com.carspares.inventory.repository.SparePartRepository;
import com.carspares.inventory.repository.VehicleCompatibilityRepository;

@Configuration
@Profile("!test")
public class SampleData {
    @Bean
    CommandLineRunner seedDatabase(SparePartRepository parts,
                                   VehicleCompatibilityRepository compatibilities) {
        return args -> {
            if (parts.count() > 0) {
                return;
            }

            List<SparePart> sampleParts = parts.saveAll(List.of(
                    new SparePart("BRK-1042", "Ceramic brake pad set", "Brakes", "Brembo", 24, 8,
                            new BigDecimal("68.50"), "A1-04", "Low-dust ceramic front brake pads."),
                    new SparePart("FLT-2088", "Premium oil filter", "Filters", "MANN-FILTER", 42, 12,
                            new BigDecimal("12.90"), "B2-11", "High-efficiency oil filter with anti-drainback valve."),
                    new SparePart("SUS-3310", "Front shock absorber", "Suspension", "KYB", 6, 8,
                            new BigDecimal("119.00"), "C3-02", "Gas-filled front strut for improved ride control."),
                    new SparePart("ELC-4401", "Iridium spark plug", "Electrical", "NGK", 0, 10,
                            new BigDecimal("15.75"), "D1-08", "Long-life iridium spark plug."),
                    new SparePart("ENG-5206", "Serpentine drive belt", "Engine", "Gates", 18, 6,
                            new BigDecimal("34.25"), "A4-07", "Ribbed drive belt for auxiliary systems."),
                    new SparePart("BRK-1096", "Rear brake rotor", "Brakes", "Bosch", 14, 6,
                            new BigDecimal("82.00"), "A1-09", "Vented rear brake disc."),
                    new SparePart("FLT-2112", "Engine air filter", "Filters", "K&N", 9, 8,
                            new BigDecimal("29.95"), "B2-14", "Washable high-flow replacement air filter."),
                    new SparePart("COO-6203", "Radiator hose kit", "Cooling", "Gates", 4, 5,
                            new BigDecimal("47.80"), "E2-03", "Upper and lower radiator hose replacement kit.")
            ));

            compatibilities.saveAll(List.of(
                    new VehicleCompatibility(sampleParts.get(0), "Toyota", "Corolla", 2019, 2024, "1.8L"),
                    new VehicleCompatibility(sampleParts.get(0), "Honda", "Civic", 2017, 2021, "2.0L"),
                    new VehicleCompatibility(sampleParts.get(1), "Toyota", "Camry", 2018, 2024, "2.5L"),
                    new VehicleCompatibility(sampleParts.get(1), "Honda", "Accord", 2018, 2022, "1.5L Turbo"),
                    new VehicleCompatibility(sampleParts.get(2), "Volkswagen", "Golf", 2015, 2020, "1.4L TSI"),
                    new VehicleCompatibility(sampleParts.get(3), "Ford", "Focus", 2016, 2019, "2.0L"),
                    new VehicleCompatibility(sampleParts.get(4), "BMW", "3 Series", 2017, 2023, "2.0L"),
                    new VehicleCompatibility(sampleParts.get(5), "Toyota", "Corolla", 2019, 2024, "1.8L"),
                    new VehicleCompatibility(sampleParts.get(6), "Mazda", "CX-5", 2017, 2022, "2.5L"),
                    new VehicleCompatibility(sampleParts.get(7), "Honda", "Civic", 2016, 2021, "1.5L Turbo")
            ));
        };
    }
}
