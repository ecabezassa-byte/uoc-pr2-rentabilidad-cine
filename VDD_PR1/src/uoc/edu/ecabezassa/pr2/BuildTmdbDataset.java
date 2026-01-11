package uoc.edu.ecabezassa.pr2;

import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.BufferedReader;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

public class BuildTmdbDataset {

    private static final String MOVIE_DETAILS_URL_TEMPLATE ="https://api.themoviedb.org/3/movie/%d?language=%s";

    private static final long BASE_SLEEP_MS = 250;
    private static final int YEAR_MIN = 1999;
    private static final int YEAR_MAX = 2025;

    public static void main(String[] args) throws Exception {
     
    	// Argumentso de entrada:
        // 0: CSV índice (peliculas_1999_2025.csv)
        // 1: outputDir (data/processed)
        // 2: language (es-ES)
        // 3: minVoteCount (valor por defecto: 50) 
    	
        String indexCsv = args.length > 0 ? args[0] : "peliculas_1999_2025.csv";
        String outputDir = args.length > 1 ? args[1] : "data/processed";
        String language = args.length > 2 ? args[2] : "es-ES";
        int minVoteCount = args.length > 3 ? Integer.parseInt(args[3]) : 50;

        // El bearer hay que obtenerlo de la web de TMDB
        String bearer = "XXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXX";
        
        if (bearer == null || bearer.isBlank()) {
            throw new IllegalStateException("Falta la variable de entorno TMDB_BEARER");
        }

        Path input = Paths.get(indexCsv);
        Path out = Paths.get(outputDir);
        Files.createDirectories(out);

        Path moviesOut = out.resolve("movies.json");
        Path movieGenresOut = out.resolve("movie_genres.json");
        Path movieCountriesOut = out.resolve("movie_countries.json");
        Path genreHierarchyOut = out.resolve("genre_hierarchy.json");
        Path countryRegionOut = out.resolve("country_region.json");

        HttpClient client = HttpClient.newHttpClient();
        ObjectMapper mapper = new ObjectMapper();

        // Leemos IDs
        Set<Integer> ids = readIdsFromIndexCsv(input, minVoteCount);
        System.out.println("IDs tras filtro vote_count>=" + minVoteCount + ": " + ids.size());

        // Para plantillas
        Set<String> uniqueGenres = new TreeSet<>();
        Set<String> uniqueCountries = new TreeSet<>();

        JsonFactory jf = mapper.getFactory();

        try (JsonGenerator gMovies = jf.createGenerator(Files.newBufferedWriter(moviesOut, StandardCharsets.UTF_8));
             JsonGenerator gMG = jf.createGenerator(Files.newBufferedWriter(movieGenresOut, StandardCharsets.UTF_8));
             JsonGenerator gMC = jf.createGenerator(Files.newBufferedWriter(movieCountriesOut, StandardCharsets.UTF_8))) {

            gMovies.useDefaultPrettyPrinter();
            gMG.useDefaultPrettyPrinter();
            gMC.useDefaultPrettyPrinter();
            gMovies.writeStartArray();
            gMG.writeStartArray();
            gMC.writeStartArray();

            int ok = 0, skipped = 0, errors = 0;

            for (int id : ids) {
            	
                try {
                    JsonNode details = fetchMovieDetails(client, mapper, bearer, id, language);

                    String releaseDate = textOrNull(details, "release_date");
                    Integer year = extractYear(releaseDate);
                    if (year == null || year < YEAR_MIN || year > YEAR_MAX) {
                        skipped++;
                        continue;
                    }

                    // Campos base
                    String title = textOrNull(details, "title");
                    String originalLanguage = textOrNull(details, "original_language");
                    boolean adult = boolOrFalse(details, "adult");
                    double popularity = doubleOrZero(details, "popularity");
                    double voteAverage = doubleOrZero(details, "vote_average");
                    long voteCount = longOrZero(details, "vote_count");
                    int runtime = intOrZero(details, "runtime");
                    long budget = longOrZero(details, "budget");
                    long revenue = longOrZero(details, "revenue");

                    Long profit = null;
                    Double roi = null;
                    if (budget > 0 && revenue > 0) {
                        profit = revenue - budget;
                        roi = (double) revenue / (double) budget;
                    }

                    // spoken_languages
                    int nSpokenLanguages = 0;
                    JsonNode langs = details.get("spoken_languages");
                    if (langs != null && langs.isArray()) nSpokenLanguages = langs.size();

                    // production_countries
                    JsonNode pc = details.get("production_countries");
                    int nProductionCountries = 0;
                    if (pc != null && pc.isArray()) nProductionCountries = pc.size();

                    String decade = decadeLabel(year);

                    // movies.json
                    gMovies.writeStartObject();
                    gMovies.writeNumberField("id", id);
                    gMovies.writeStringField("title", safeString(title));
                    gMovies.writeStringField("release_date", safeString(releaseDate));
                    gMovies.writeNumberField("year", year);
                    gMovies.writeStringField("decade", decade);

                    gMovies.writeNumberField("budget", budget);
                    gMovies.writeNumberField("revenue", revenue);
                    if (profit == null) gMovies.writeNullField("profit"); else gMovies.writeNumberField("profit", profit);
                    if (roi == null) gMovies.writeNullField("roi"); else gMovies.writeNumberField("roi", roi);

                    gMovies.writeNumberField("runtime", runtime);
                    gMovies.writeNumberField("popularity", popularity);
                    gMovies.writeNumberField("vote_average", voteAverage);
                    gMovies.writeNumberField("vote_count", voteCount);

                    gMovies.writeStringField("original_language", safeString(originalLanguage));
                    gMovies.writeBooleanField("adult", adult);

                    gMovies.writeNumberField("n_spoken_languages", nSpokenLanguages);
                    gMovies.writeNumberField("n_production_countries", nProductionCountries);
                    gMovies.writeEndObject();

                    // movie_genres.json (id,genre)
                    JsonNode genres = details.get("genres");
                    if (genres != null && genres.isArray()) {
                        for (JsonNode gg : genres) {
                            String gname = gg.hasNonNull("name") ? gg.get("name").asText() : null;
                            if (gname == null || gname.isBlank()) continue;
                            uniqueGenres.add(gname);

                            gMG.writeStartObject();
                            gMG.writeNumberField("id", id);
                            gMG.writeStringField("genre", gname);
                            gMG.writeEndObject();
                        }
                    }

                    // movie_countries.json (id,country)
                    if (pc != null && pc.isArray()) {
                        for (JsonNode cc : pc) {
                            String cname = cc.hasNonNull("name") ? cc.get("name").asText() : null;
                            if (cname == null || cname.isBlank()) continue;
                            uniqueCountries.add(cname);

                            gMC.writeStartObject();
                            gMC.writeNumberField("id", id);
                            gMC.writeStringField("country", cname);
                            gMC.writeEndObject();
                        }
                    }

                    ok++;
                    if (ok % 250 == 0) {
                        System.out.println("OK: " + ok + " | skipped: " + skipped + " | errors: " + errors);
                    }

                    Thread.sleep(BASE_SLEEP_MS);

                } catch (Exception ex) {
                    errors++;
                    System.err.println("Error con id=" + id + " -> " + ex.getMessage());
                    Thread.sleep(1000);
                }
            }

            gMovies.writeEndArray();
            gMG.writeEndArray();
            gMC.writeEndArray();

            System.out.println("======================================");
            System.out.println("FIN");
            System.out.println("OK: " + ok + " | skipped: " + skipped + " | errors: " + errors);
            System.out.println("Escritos:");
            System.out.println(" - " + moviesOut.toAbsolutePath());
            System.out.println(" - " + movieGenresOut.toAbsolutePath());
            System.out.println(" - " + movieCountriesOut.toAbsolutePath());
        }

        // Plantillas para los gráficos que tienen jerarquia
        writeGenreHierarchyTemplate(mapper, genreHierarchyOut, uniqueGenres);
        writeCountryRegionTemplate(mapper, countryRegionOut, uniqueCountries);

        System.out.println("Plantillas:");
        System.out.println(" - " + genreHierarchyOut.toAbsolutePath());
        System.out.println(" - " + countryRegionOut.toAbsolutePath());
    }

    // ======= CSV index reader =======
    private static Set<Integer> readIdsFromIndexCsv(Path csv, int minVoteCount) throws IOException {
        // CSV columnas: year,id,title,original_title,release_date,original_language,popularity,vote_average,vote_count,genre_ids
        Set<Integer> ids = new LinkedHashSet<>();
        try (BufferedReader br = Files.newBufferedReader(csv, StandardCharsets.UTF_8)) {
            String line;
            boolean first = true;
            while ((line = br.readLine()) != null) {
                if (first) { first = false; continue; } // header
                List<String> cols = splitCsvLine(line);
                if (cols.size() < 9) continue;

                Integer id = tryInt(cols.get(1));
                Integer voteCount = tryInt(cols.get(8));

                if (id == null) continue;
                if (voteCount == null || voteCount < minVoteCount) continue;

                ids.add(id);
            }
        }
        return ids;
    }

    private static List<String> splitCsvLine(String line) {
        List<String> out = new ArrayList<>();
        StringBuilder sb = new StringBuilder();
        boolean inQuotes = false;

        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);

            if (c == '"') {
                // Escapado "" dentro de comillas
                if (inQuotes && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    sb.append('"');
                    i++;
                } else {
                    inQuotes = !inQuotes;
                }
            } else if (c == ',' && !inQuotes) {
                out.add(sb.toString());
                sb.setLength(0);
            } else {
                sb.append(c);
            }
        }
        out.add(sb.toString());
        return out;
    }

    private static Integer tryInt(String s) {
        try { return Integer.parseInt(s.trim()); } catch (Exception e) { return null; }
    }

    // ======= TMDB =======
    private static JsonNode fetchMovieDetails(HttpClient client, ObjectMapper mapper, String bearer, int movieId, String language)
            throws IOException, InterruptedException {

        String url = String.format(MOVIE_DETAILS_URL_TEMPLATE, movieId, language);
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .header("accept", "application/json")
                .header("Authorization", "Bearer " + bearer)
                .GET()
                .build();

        HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() == 429) {
            Optional<Long> wait = parseRetryAfter(resp.headers());
            long ms = wait.map(s -> s * 1000).orElse(5000L);
            Thread.sleep(ms);

            HttpResponse<String> resp2 = client.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp2.statusCode() >= 400) {
                throw new IOException("HTTP " + resp2.statusCode() + " al reintentar /movie/" + movieId);
            }
            return mapper.readTree(resp2.body());
        }

        if (resp.statusCode() >= 400) {
            throw new IOException("HTTP " + resp.statusCode() + " en /movie/" + movieId);
        }

        return mapper.readTree(resp.body());
    }

    private static Optional<Long> parseRetryAfter(HttpHeaders headers) {
        return headers.firstValue("Retry-After").flatMap(v -> {
            try { return Optional.of(Long.parseLong(v.trim())); } catch (Exception e) { return Optional.empty(); }
        });
    }

    private static void writeGenreHierarchyTemplate(ObjectMapper mapper, Path out, Set<String> genres) throws IOException {
        List<Map<String, String>> rows = new ArrayList<>();
        for (String g : genres) {
            Map<String, String> r = new LinkedHashMap<>();
            r.put("genre", g);
            r.put("macro_genre", "");
            rows.add(r);
        }
        mapper.writerWithDefaultPrettyPrinter().writeValue(out.toFile(), rows);
    }

    private static void writeCountryRegionTemplate(ObjectMapper mapper, Path out, Set<String> countries) throws IOException {
        List<Map<String, String>> rows = new ArrayList<>();
        for (String c : countries) {
            Map<String, String> r = new LinkedHashMap<>();
            r.put("country", c);
            r.put("region", "");
            rows.add(r);
        }
        mapper.writerWithDefaultPrettyPrinter().writeValue(out.toFile(), rows);
    }

    // ======= helpers JSON =======
    private static String textOrNull(JsonNode n, String field) {
        return (n != null && n.hasNonNull(field)) ? n.get(field).asText() : null;
    }
    private static boolean boolOrFalse(JsonNode n, String field) {
        return (n != null && n.hasNonNull(field)) && n.get(field).asBoolean(false);
    }
    private static int intOrZero(JsonNode n, String field) {
        return (n != null && n.hasNonNull(field)) ? n.get(field).asInt(0) : 0;
    }
    private static long longOrZero(JsonNode n, String field) {
        return (n != null && n.hasNonNull(field)) ? n.get(field).asLong(0) : 0L;
    }
    private static double doubleOrZero(JsonNode n, String field) {
        return (n != null && n.hasNonNull(field)) ? n.get(field).asDouble(0.0) : 0.0;
    }
    private static Integer extractYear(String releaseDate) {
        if (releaseDate == null || releaseDate.length() < 4) return null;
        try { return Integer.parseInt(releaseDate.substring(0, 4)); } catch (Exception e) { return null; }
    }
    private static String decadeLabel(int year) {
        int d = (year / 10) * 10;
        return d + "s";
    }
    private static String safeString(String s) { return s == null ? "" : s; }
}
