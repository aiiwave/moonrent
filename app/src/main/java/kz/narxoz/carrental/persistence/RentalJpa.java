package kz.narxoz.carrental.persistence;

import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import kz.narxoz.carrental.domain.Rental;
import kz.narxoz.carrental.domain.RentalStatus;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class RentalJpa {

    private final EntityManager em;

    public RentalJpa(EntityManager em) {
        this.em = em;
    }

    @Transactional
    public void insert(UUID id, String businessKey, String status, String title) {
        insert(id, businessKey, status, title, null);
    }

    @Transactional
    public void insert(UUID id, String businessKey, String status, String title, UUID customerId) {
        em.persist(new RentalEntity(id, businessKey, status, title, customerId));
        em.flush();
    }

    @Transactional
    public void insertBooking(UUID id, String businessKey, String status, String title, UUID customerId, UUID carId,
                              LocalDate startDate, LocalDate endDate, BigDecimal totalPrice, boolean childSeat,
                              boolean gps) {
        em.persist(new RentalEntity(id, businessKey, status, title, customerId, carId, startDate, endDate,
                totalPrice, childSeat, gps));
        em.flush();
    }

    public int count(String businessKey) {
        Long n = em.createQuery(
                        "select count(r) from RentalEntity r where r.businessKey = :key", Long.class)
                .setParameter("key", businessKey)
                .getSingleResult();
        return n.intValue();
    }

    public Optional<Rental> findById(UUID id) {
        return Optional.ofNullable(em.find(RentalEntity.class, id))
                .map(e -> new Rental(e.getId(), e.getBusinessKey(), toStatus(e.getStatus()), e.getTitle()));
    }

    public Optional<RentalStatus> findStatus(String businessKey) {
        return em.createQuery(
                        "select r.status from RentalEntity r where r.businessKey = :key", String.class)
                .setParameter("key", businessKey)
                .getResultList()
                .stream()
                .findFirst()
                .map(RentalJpa::toStatus);
    }

    private static RentalStatus toStatus(String text) {
        try {
            return RentalStatus.parse(text);
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException("Unknown status in database: " + text, ex);
        }
    }
}
