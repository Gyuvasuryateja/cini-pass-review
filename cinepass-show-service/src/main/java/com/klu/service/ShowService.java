package com.klu.service;

import com.klu.entity.Show;
import com.klu.exception.ResourceNotFoundException;
import com.klu.repo.ShowRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.util.List;

@Service
public class ShowService {

    private static final Logger log = LoggerFactory.getLogger(ShowService.class);

    private final ShowRepository showRepository;
    private final RestClient restClient;

    public ShowService(ShowRepository showRepository, RestClient.Builder restClientBuilder) {
        this.showRepository = showRepository;
        this.restClient = restClientBuilder.build();
    }

    public List<Show> getAllShows() {
        return showRepository.findAll();
    }

    public Show getShowById(Long id) {
        return showRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Show not found with id: " + id));
    }

    public List<Show> getShowsByMovieId(Long movieId) {
        return showRepository.findByMovieId(movieId);
    }

    public Show createShow(Show show) {
        verifyMovieExists(show.getMovieId());
        show.setId(null);
        if (show.getTotalSeats() == null) {
            show.setTotalSeats(50);
        }
        if (show.getTicketPrice() == null) {
            show.setTicketPrice(250.0);
        }
        if (show.getTheaterName() == null || show.getTheaterName().isBlank()) {
            show.setTheaterName("CinePass Multiplex");
        }
        Show saved = showRepository.save(show);
        initializeSeatsInBookingService(saved.getId(), saved.getTotalSeats());
        return saved;
    }

    public Show updateShow(Long id, Show updated) {
        Show existing = getShowById(id);
        if (!existing.getMovieId().equals(updated.getMovieId())) {
            verifyMovieExists(updated.getMovieId());
        }
        existing.setMovieId(updated.getMovieId());
        existing.setScreen(updated.getScreen());
        if (updated.getTheaterName() != null && !updated.getTheaterName().isBlank()) {
            existing.setTheaterName(updated.getTheaterName());
        }
        existing.setShowDate(updated.getShowDate());
        existing.setShowTime(updated.getShowTime());
        existing.setTotalSeats(updated.getTotalSeats());
        existing.setTicketPrice(updated.getTicketPrice());
        return showRepository.save(existing);
    }

    public void deleteShow(Long id) {
        Show existing = getShowById(id);
        showRepository.delete(existing);
    }

    private void verifyMovieExists(Long movieId) {
        try {
            restClient.get()
                    .uri("http://CINEPASS-MOVIE-SERVICE/movies/{id}", movieId)
                    .retrieve()
                    .toBodilessEntity();
        } catch (HttpClientErrorException.NotFound ex) {
            throw new ResourceNotFoundException("Cannot create show: Movie not found with id: " + movieId);
        } catch (Exception ex) {
            log.warn("Movie verification skipped (Movie service unreachable): {}", ex.getMessage());
        }
    }

    private void initializeSeatsInBookingService(Long showId, Integer totalSeats) {
        try {
            restClient.post()
                    .uri("http://CINEPASS-BOOKING-SERVICE/bookings/shows/{showId}/seats/init?totalSeats={totalSeats}",
                            showId, totalSeats)
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception ex) {
            log.warn("Seat initialization deferred for show {}: {}", showId, ex.getMessage());
        }
    }
}
