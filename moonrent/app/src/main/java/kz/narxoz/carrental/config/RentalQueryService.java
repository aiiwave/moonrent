package kz.narxoz.carrental.config;

import java.util.List;
import java.util.UUID;
import kz.narxoz.carrental.domain.Rental;
import kz.narxoz.carrental.domain.RentalNotFound;
import kz.narxoz.carrental.domain.RentalView;
import kz.narxoz.carrental.domain.UserNotFound;
import kz.narxoz.carrental.persistence.RentalJdbc;
import kz.narxoz.carrental.persistence.RentalJpa;
import kz.narxoz.carrental.persistence.UserJdbc;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RentalQueryService {

    private final RentalJpa rentals;
    private final RentalJdbc views;
    private final UserJdbc users;

    public RentalQueryService(RentalJpa rentals, RentalJdbc views, UserJdbc users) {
        this.rentals = rentals;
        this.views = views;
        this.users = users;
    }

    @Transactional(readOnly = true)
    public List<RentalView> list(String username, boolean staff) {
        if (staff) {
            return views.findViews(null);
        }
        UUID me = users.findIdByUsername(username).orElseThrow(() -> new UserNotFound(username));
        return views.findViews(me);
    }

    @Transactional(readOnly = true)
    public RentalView getFor(UUID id, String username, boolean staff) {
        RentalView view = views.findViewById(id).orElseThrow(() -> new RentalNotFound(id.toString()));
        if (!staff && !username.equals(view.customer())) {
            throw new RentalNotFound(id.toString());
        }
        return view;
    }

    @Transactional(readOnly = true)
    public Rental get(UUID id) {
        return rentals.findById(id).orElseThrow(() -> new RentalNotFound(id.toString()));
    }
}
