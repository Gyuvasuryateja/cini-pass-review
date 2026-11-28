package com.klu.repo;

import com.klu.entity.Movie;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface MovieRepository extends JpaRepository<Movie, Long> {

    @Query("""
            SELECT m FROM Movie m
            WHERE (:title IS NULL OR LOWER(m.title) LIKE LOWER(CONCAT('%', :title, '%')))
              AND (:genre IS NULL OR LOWER(m.genre) = LOWER(:genre))
              AND (:language IS NULL OR LOWER(m.language) = LOWER(:language))
            """)
    List<Movie> searchMovies(
            @Param("title") String title,
            @Param("genre") String genre,
            @Param("language") String language);
}
