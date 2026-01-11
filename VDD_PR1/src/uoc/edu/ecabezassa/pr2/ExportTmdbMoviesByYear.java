package uoc.edu.ecabezassa.pr2;

import java.io.BufferedWriter;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import com.fasterxml.jackson.databind.ObjectMapper;

public class ExportTmdbMoviesByYear {

	private static final String API_URL_TEMPLATE =
			"https://api.themoviedb.org/3/discover/movie" +
					"?include_adult=false" +
					"&include_video=false" +
					"&vote_count.gte=50" +
					"&language=es-ES" +
					"&sort_by=popularity.desc" +
					"&primary_release_year=%d" +
					"&page=%d";

	// El bearer hay que obtenerlo de la web TMDB
	private static final String AUTH_HEADER = "Bearer XXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXX"; 

	public static void main(String[] args) throws IOException, InterruptedException {

		HttpClient client = HttpClient.newHttpClient();
		ObjectMapper mapper = new ObjectMapper();

		Path csvPath = Path.of("peliculas_1999_2025.csv");

		try (BufferedWriter writer = Files.newBufferedWriter(csvPath, StandardCharsets.UTF_8)) {

			// 1) Cabecera del CSV
			writer.write("year,id,title,original_title,release_date,original_language,popularity,vote_average,vote_count,genre_ids");
			writer.newLine();

			int totalEscritas = 0;

			// 2) Bucle por años
			for (int year = 1999; year <= 2025; year++) {
				System.out.println("==== Procesando año " + year + " ====");

				int page = 1;

				// Primera página del año
				MovieResponse firstResponse = fetchPage(client, mapper, year, page);

				if (firstResponse.getResults() == null || firstResponse.getResults().isEmpty()) {
					System.out.println("Sin resultados para " + year);
					continue;
				}

				int totalPages = firstResponse.getTotalPages();
				// Límite máximo de páginas que TMDb permite
				int lastPage = Math.min(totalPages, 1000);

				System.out.println("Año " + year + " -> total_pages=" + totalPages +
						", usando hasta page=" + lastPage +
						", total_results reportados=" + firstResponse.getTotalResults());

				// Escribimos la primera página
				totalEscritas += writeMoviesToCsv(year, firstResponse, writer);

				// 3) Resto de páginas del año
				for (page = 2; page <= lastPage; page++) {
					MovieResponse response = fetchPage(client, mapper, year, page);

					if (response.getResults() == null || response.getResults().isEmpty()) {
						System.out.println("Página " + page + " vacía para " + year + ", corto el bucle de este año.");
						break;
					}

					int escritasPagina = writeMoviesToCsv(year, response, writer);
					totalEscritas += escritasPagina;

					System.out.println("Año " + year + " - página " + page +
							" -> " + escritasPagina + " pelis");

					// Forzar escritura a disco
					writer.flush();
				}
			}

			System.out.println("======================================");
			System.out.println("Export terminado.");
			System.out.println("Total de películas escritas: " + totalEscritas);
			System.out.println("CSV generado en: " + csvPath.toAbsolutePath());
		}
	}

	private static MovieResponse fetchPage(HttpClient client, ObjectMapper mapper, int year, int page)
			throws IOException, InterruptedException {

		String url = String.format(API_URL_TEMPLATE, year, page);
		URI uri = URI.create(url);

		HttpRequest request = HttpRequest.newBuilder()
				.uri(uri)
				.header("accept", "application/json")
				.header("Authorization", AUTH_HEADER)
				.GET()
				.build();

		HttpResponse<String> responseX =
				client.send(request, HttpResponse.BodyHandlers.ofString());

		return mapper.readValue(responseX.body(), MovieResponse.class);
	}

	private static int writeMoviesToCsv(int year, MovieResponse response, BufferedWriter writer) throws IOException {
		if (response.getResults() == null) return 0;

		int count = 0;
		for (Movie movie : response.getResults()) {
			String line = buildCsvLine(year, movie);
			writer.write(line);
			writer.newLine();
			count++;
		}
		return count;
	}

	private static String buildCsvLine(int year, Movie m) {
		String genres = "";
		if (m.getGenreIds() != null && !m.getGenreIds().isEmpty()) {
			genres = m.getGenreIds().stream()
					.map(Object::toString)
					.reduce((a, b) -> a + "|" + b)
					.orElse("");
		}

		return  year + "," +
		m.getId() + "," +
		escapeCsv(m.getTitle()) + "," +
		escapeCsv(m.getOriginalTitle()) + "," +
		escapeCsv(m.getReleaseDate()) + "," +
		escapeCsv(m.getOriginalLanguage()) + "," +
		m.getPopularity() + "," +
		m.getVoteAverage() + "," +
		m.getVoteCount() + "," +
		escapeCsv(genres);
	}

	// Escapado básico para CSV
	private static String escapeCsv(String value) {
		if (value == null) return "";
		String v = value.replace("\"", "\"\"");
		if (v.contains(",") || v.contains("\"") || v.contains("\n") || v.contains("\r")) {
			return "\"" + v + "\"";
		}
		return v;
	}
}
