package com.mohamedbenzraidi.proconnect.profile;

import com.mohamedbenzraidi.proconnect.ApiTestSupport;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

class AvatarApiTests extends ApiTestSupport {

    @Test
    void uploadedPhotoBecomesASquareJpegForOtherMembers() throws Exception {
        TestUser owner = newUser("STUDENT");

        var response = upload(owner, png(900, 600));
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(json(response).path("avatarUrl").asString()).isEqualTo("/api/v1/avatars/" + owner.id());

        var photo = photo(owner.id(), newUser("RECRUITER"));
        assertThat(photo.statusCode()).isEqualTo(200);
        assertThat(photo.headers().firstValue("Content-Type")).contains("image/jpeg");
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(photo.body()));
        assertThat(image.getWidth()).isEqualTo(512);
        assertThat(image.getHeight()).isEqualTo(512);
    }

    @Test
    void removedPhotoIsGone() throws Exception {
        TestUser owner = newUser("STUDENT");
        upload(owner, png(100, 100));

        var response = call("DELETE", "/profile/me/avatar", owner, null);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(json(response).path("avatarUrl").isNull()).isTrue();
        assertThat(photo(owner.id(), owner).statusCode()).isEqualTo(404);
        assertThat(call("DELETE", "/profile/me/avatar", owner, null).statusCode()).isEqualTo(200);
    }

    @Test
    void fileThatIsNotAnImageIsRejected() throws Exception {
        TestUser owner = newUser("STUDENT");

        assertThat(upload(owner, "<html></html>".getBytes()).statusCode()).isEqualTo(400);
        assertThat(photo(owner.id(), owner).statusCode()).isEqualTo(404);
    }

    @Test
    void photosRequireALogin() throws Exception {
        assertThat(call("GET", "/avatars/" + newUser("STUDENT").id(), null, null).statusCode()).isEqualTo(401);
    }

    private static byte[] png(int width, int height) throws Exception {
        var output = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB), "png", output);
        return output.toByteArray();
    }

    private HttpResponse<String> upload(TestUser user, byte[] file) throws Exception {
        var body = new ByteArrayOutputStream();
        body.write("--X\r\nContent-Disposition: form-data; name=\"photo\"; filename=\"p\"\r\n\r\n".getBytes());
        body.write(file);
        body.write("\r\n--X--\r\n".getBytes());
        return HttpClient.newHttpClient().send(request("/profile/me/avatar", user)
                .header("Content-Type", "multipart/form-data; boundary=X")
                .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray())).build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<byte[]> photo(String userId, TestUser reader) throws Exception {
        return HttpClient.newHttpClient().send(request("/avatars/" + userId, reader).build(), HttpResponse.BodyHandlers.ofByteArray());
    }

    private HttpRequest.Builder request(String path, TestUser user) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port() + "/api/v1" + path))
                .header("Authorization", "Bearer " + user.token());
    }
}
