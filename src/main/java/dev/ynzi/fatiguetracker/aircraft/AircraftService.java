package dev.ynzi.fatiguetracker.aircraft;

import dev.ynzi.fatiguetracker.aircraft.dto.AircraftRequest;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class AircraftService {

    /** Nom posé par la migration V1. */
    private static final String REGISTRATION_CONSTRAINT = "uk_aircraft_registration";

    private final AircraftRepository aircraftRepository;

    public AircraftService(AircraftRepository aircraftRepository) {
        this.aircraftRepository = aircraftRepository;
    }

    public List<Aircraft> findAll() {
        return aircraftRepository.findAll();
    }

    public Aircraft findById(Long id) {
        return aircraftRepository.findById(id)
                .orElseThrow(() -> new AircraftNotFoundException(id));
    }

    @Transactional
    public Aircraft create(AircraftRequest request) {
        Aircraft aircraft = new Aircraft(request.registration(), request.model(), request.flightHours());
        return saveWithUniqueRegistration(aircraft);
    }

    @Transactional
    public Aircraft update(Long id, AircraftRequest request) {
        Aircraft existing = findById(id);
        existing.replaceDetails(request.registration(), request.model(), request.flightHours());
        return saveWithUniqueRegistration(existing);
    }

    @Transactional
    public void delete(Long id) {
        Aircraft existing = findById(id);
        aircraftRepository.delete(existing);
    }

    /**
     * La contrainte d'unicité en base fait foi : un contrôle préalable laisserait passer deux
     * créations simultanées. Le flush immédiat fait remonter la violation ici plutôt qu'au
     * commit, où elle finissait en 500.
     */
    private Aircraft saveWithUniqueRegistration(Aircraft aircraft) {
        String registration = aircraft.getRegistration();
        try {
            return aircraftRepository.saveAndFlush(aircraft);
        } catch (DataIntegrityViolationException e) {
            if (e.getCause() instanceof ConstraintViolationException violation
                    && REGISTRATION_CONSTRAINT.equalsIgnoreCase(violation.getConstraintName())) {
                throw new DuplicateRegistrationException(registration, e);
            }
            throw e;
        }
    }
}
