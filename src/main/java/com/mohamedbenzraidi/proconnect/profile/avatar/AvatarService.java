package com.mohamedbenzraidi.proconnect.profile.avatar;

import com.mohamedbenzraidi.proconnect.common.exception.ApiException;
import com.mohamedbenzraidi.proconnect.profile.ProfileService;
import com.mohamedbenzraidi.proconnect.profile.dto.ProfileDto;
import com.mohamedbenzraidi.proconnect.user.User;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AvatarService {

    private static final int SIZE = 512;
    private static final int MAX_DIMENSION = 6000;

    private final AvatarRepository avatarRepository;
    private final ProfileService profileService;

    @Transactional
    public ProfileDto save(User user, byte[] upload) {
        avatarRepository.save(new Avatar(user.getId(), toSquareJpeg(upload)));
        return profileService.updateAvatarUrl(user.getEmail(), "/api/v1/avatars/" + user.getId());
    }

    @Transactional
    public ProfileDto remove(User user) {
        avatarRepository.deleteById(user.getId());
        return profileService.updateAvatarUrl(user.getEmail(), null);
    }

    @Transactional(readOnly = true)
    public byte[] find(UUID userId) {
        return avatarRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Aucune photo de profil"))
                .getImage();
    }

    /**
     * L'image est redessinée, jamais stockée telle quelle : un fichier qui n'est pas une image est refusé,
     * et les données cachées de la photo (lieu, appareil) disparaissent.
     */
    private static byte[] toSquareJpeg(byte[] upload) {
        BufferedImage source = read(upload);
        int side = Math.min(source.getWidth(), source.getHeight());
        int x = (source.getWidth() - side) / 2;
        int y = (source.getHeight() - side) / 2;

        BufferedImage square = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = square.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        graphics.drawImage(source, 0, 0, SIZE, SIZE, x, y, x + side, y + side, Color.WHITE, null);
        graphics.dispose();

        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            ImageIO.write(square, "jpeg", output);
            return output.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("Could not encode the avatar", e);
        }
    }

    private static BufferedImage read(byte[] upload) {
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(upload))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw invalidImage();
            ImageReader reader = readers.next();
            try {
                reader.setInput(input);
                // Vérifié avant de décoder : un petit fichier peut annoncer une image énorme.
                if (reader.getWidth(0) > MAX_DIMENSION || reader.getHeight(0) > MAX_DIMENSION) {
                    throw new ApiException(HttpStatus.BAD_REQUEST, "Cette image est trop grande");
                }
                return reader.read(0);
            } finally {
                reader.dispose();
            }
        } catch (IOException | IllegalArgumentException e) {
            throw invalidImage();
        }
    }

    private static ApiException invalidImage() {
        return new ApiException(HttpStatus.BAD_REQUEST, "Ce fichier n'est pas une image lisible (JPEG ou PNG)");
    }
}
