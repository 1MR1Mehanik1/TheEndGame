package gcapi_model_animation.api.gcma.raw.pojo;

import com.fasterxml.jackson.databind.*;

import java.io.IOException;

public class Converter {
	public static RawGCmaModel fromJsonString(String json) throws IOException { return getObjectReader().readValue(json); }
	public static String toJsonString(RawGCmaModel obj) throws IOException { return getObjectWriter().writeValueAsString(obj); }

	private static ObjectReader reader;
	private static ObjectWriter writer;

	private static void instantiateMapper() {
		ObjectMapper mapper = new ObjectMapper();
		mapper.configure(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS, false);
		mapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false); // Disabling unknown variables
		reader = mapper.readerFor(RawGCmaModel.class);
		writer = mapper.writerFor(RawGCmaModel.class);
	}

	private static ObjectReader getObjectReader() {
		if (reader == null) instantiateMapper();
		return reader;
	}

	private static ObjectWriter getObjectWriter() {
		if (writer == null) instantiateMapper();
		return writer;
	}
}
