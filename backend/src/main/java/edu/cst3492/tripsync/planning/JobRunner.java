package edu.cst3492.tripsync.planning;

import edu.cst3492.tripsync.geography.GeographyViews;
import edu.cst3492.tripsync.geography.PlacesService;
import edu.cst3492.tripsync.media.MediaService;
import edu.cst3492.tripsync.shared.ApiException;
import edu.cst3492.tripsync.shared.Views;
import jakarta.annotation.Resource;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import jakarta.enterprise.concurrent.ManagedExecutorService;
import jakarta.enterprise.concurrent.ManagedScheduledExecutorService;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

/**
 * Runs planning jobs outside the request thread and outside any trip lock. The model and map calls
 * happen here; only the final short transaction in {@link PlanningService#completeJob} takes the lock.
 */
@ApplicationScoped
public class JobRunner {

    private static final Logger LOG = Logger.getLogger(JobRunner.class.getName());
    private static final Duration PHOTO_TIMEOUT = Duration.ofSeconds(8);

    @Inject
    private PlanningService service;

    @Inject
    private AgentModel model;

    @Inject
    private PlacesService places;

    @Inject
    private MediaService media;

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(PHOTO_TIMEOUT).build();

    @Resource(lookup = "java:comp/DefaultManagedExecutorService")
    private ManagedExecutorService executor;

    @Resource(lookup = "java:comp/DefaultManagedScheduledExecutorService")
    private ManagedScheduledExecutorService scheduler;

    public void submit(long jobId, long tripId, long accountId) {
        PlanningDeadline deadline = service.deadline(jobId);
        FutureTask<Void> work = new FutureTask<>(() -> run(jobId, tripId, accountId, deadline), null);
        // The timer also covers blocked HTTP calls. Persist the timeout before interrupting I/O.
        var timeout = scheduler.schedule(() -> {
            if (service.failJob(jobId, "TIMEOUT")) {
                work.cancel(true);
            }
        }, deadline.remainingNanos(), TimeUnit.NANOSECONDS);
        executor.execute(() -> {
            try {
                work.run();
            } finally {
                timeout.cancel(false);
            }
        });
    }

    private void run(long jobId, long tripId, long accountId, PlanningDeadline deadline) {
        try {
            if (!service.markRunning(jobId)) {
                return;
            }
            deadline.check();
            PlanContext ctx = service.context(tripId, accountId);
            PlanningViews.Job job = service.job(tripId, accountId, jobId);
            PlanningViews.Plan plan = job.request;
            PlanningViews.Draft draft;
            if ("JAVA".equals(plan.source)) {
                draft = JavaPlanner.plan(ctx, plan);
            } else {
                draft = AgentEngine.run(ctx, plan, model, new AgentTools(ctx, places), deadline);
            }
            deadline.check();
            draft = locate(ctx, draft, accountId, deadline);
            deadline.check();
            service.completeJob(jobId, tripId, draft);
        } catch (AgentException failure) {
            service.failJob(jobId, failure.code());
        } catch (ApiException failure) {
            service.failJob(jobId, failure.code());
        } catch (RuntimeException failure) {
            LOG.log(Level.WARNING, "Planning job " + jobId + " failed unexpectedly", failure);
            service.failJob(jobId, "FAILED");
        }
    }

    /**
     * New activities drafted by the model usually carry a name and a short reason only. Resolve
     * their coordinates, address, opening hours, description, reference link and cover photo
     * through the place service before the candidate is stored, so the proposal looks complete
     * in the document and on the map. Runs outside the trip lock and never fails the job when the
     * lookup is unavailable.
     */
    private PlanningViews.Draft locate(PlanContext ctx, PlanningViews.Draft draft, long accountId, PlanningDeadline deadline) {
        if (draft == null || draft.changes == null) {
            return draft;
        }
        for (PlanningViews.Change change : draft.changes) {
            deadline.check();
            if (!"ADD".equals(change.kind) || change.newActivity == null) {
                continue;
            }
            Views.ProposalInput input = change.newActivity;
            if (input.name == null || input.name.isBlank()) {
                continue;
            }
            PlanContext.CityInfo city = ctx.city(input.cityId);
            boolean needsPlace = input.latitude == null || input.longitude == null
                    || input.placeId == null || input.placeId.isBlank()
                    || input.location == null || input.location.isBlank()
                    || input.description == null || input.description.isBlank()
                    || input.link == null || input.link.isBlank()
                    || input.coverId == null || input.hours == null;
            if (!needsPlace) {
                continue;
            }
            String query = city == null ? input.name : city.name + " " + input.name;
            try {
                List<GeographyViews.Place> found = places.search(query);
                if (found.isEmpty() && city != null) {
                    found = places.search(input.name);
                }
                if (found.isEmpty()) {
                    continue;
                }
                GeographyViews.Place best = found.get(0);
                if (best.latitude != null && best.longitude != null) {
                    input.latitude = best.latitude;
                    input.longitude = best.longitude;
                }
                if (input.placeId == null || input.placeId.isBlank()) {
                    input.placeId = best.placeId;
                }
                if (input.location == null || input.location.isBlank()) {
                    input.location = best.address == null || best.address.isBlank() ? best.name : best.address;
                }
                if (input.hours == null && best.hours != null) {
                    input.hours = best.hours;
                }
                if (input.description == null || input.description.isBlank()) {
                    input.description = describe(best, city);
                }
                if (input.link == null || input.link.isBlank()) {
                    input.link = mapLink(best, city);
                }
                if (input.coverId == null && best.image != null && !best.image.isBlank()) {
                    byte[] bytes = fetchImage(best.image);
                    if (bytes != null && bytes.length > 0 && bytes.length <= MediaService.MAX_BYTES) {
                        input.coverId = media.store(accountId, bytes);
                    }
                }
            } catch (RuntimeException failure) {
                LOG.log(Level.FINE, "Could not enrich new activity " + input.name, failure);
            }
        }
        return draft;
    }

    private String describe(GeographyViews.Place place, PlanContext.CityInfo city) {
        StringBuilder out = new StringBuilder();
        if (place.address != null && !place.address.isBlank()) {
            out.append(place.address.trim());
        }
        if (place.hours != null && !place.hours.isEmpty()) {
            if (out.length() > 0) {
                out.append(" · ");
            }
            out.append(String.join(" ", place.hours));
        }
        if (out.length() == 0) {
            out.append(place.name);
            if (city != null && city.name != null) {
                out.append(" · ").append(city.name);
            }
        }
        return out.toString();
    }

    private String mapLink(GeographyViews.Place place, PlanContext.CityInfo city) {
        String name = encode(place.name == null ? "" : place.name);
        if (place.longitude != null && place.latitude != null) {
            return "https://uri.amap.com/marker?position="
                    + String.format(Locale.ROOT, "%.6f,%.6f", place.longitude, place.latitude)
                    + "&name=" + name + "&coordinate=gaode&callnative=0";
        }
        String keyword = place.name == null ? "" : place.name;
        if (city != null && city.name != null && !city.name.isBlank()) {
            keyword = city.name + " " + keyword;
        }
        return "https://uri.amap.com/search?keyword=" + encode(keyword.trim());
    }

    private byte[] fetchImage(String url) {
        try {
            URI uri = URI.create(url.trim());
            String scheme = uri.getScheme();
            if (scheme == null || !(scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"))) {
                return null;
            }
            HttpRequest request = HttpRequest.newBuilder(uri)
                    .timeout(PHOTO_TIMEOUT)
                    .header("Accept", "image/*")
                    .GET()
                    .build();
            HttpResponse<byte[]> response = http.send(request, HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() / 100 != 2) {
                return null;
            }
            byte[] body = response.body();
            return body != null && body.length <= MediaService.MAX_BYTES ? body : null;
        } catch (Exception failure) {
            return null;
        }
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
