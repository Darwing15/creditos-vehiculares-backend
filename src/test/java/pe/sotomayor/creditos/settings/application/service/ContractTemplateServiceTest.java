package pe.sotomayor.creditos.settings.application.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import pe.sotomayor.creditos.settings.application.mapper.ContractTemplateMapper;
import pe.sotomayor.creditos.settings.application.port.ContractTemplatePreview;
import pe.sotomayor.creditos.settings.domain.model.ContractTemplateVersion;
import pe.sotomayor.creditos.settings.domain.repository.ContractTemplateRepository;
import pe.sotomayor.creditos.shared.error.ErrorCode;
import pe.sotomayor.creditos.shared.exception.ResourceNotFoundException;
import pe.sotomayor.creditos.shared.exception.ValidationException;
import pe.sotomayor.creditos.shared.security.CurrentUserProvider;

import java.time.OffsetDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import static pe.sotomayor.creditos.settings.domain.model.ContractTemplateType.DEBT_RECOGNITION;

@ExtendWith(MockitoExtension.class)
class ContractTemplateServiceTest {

    @Mock
    private ContractTemplateRepository repository;
    @Mock
    private ContractTemplatePreview preview;
    @Mock
    private CurrentUserProvider currentUser;
    @Spy
    private ContractTemplateMapper mapper = Mappers.getMapper(ContractTemplateMapper.class);

    @InjectMocks
    private ContractTemplateService service;

    @Test
    void shouldSaveOriginalAndPdfWhenWordIsValid() {
        /* Arrange */
        byte[] original = {1};
        byte[] pdf = {2};
        var version = new ContractTemplateVersion(DEBT_RECOGNITION, 1, "deuda.docx", false,
                OffsetDateTime.parse("2027-01-18T14:00:00Z"), 4L, null, null);
        when(currentUser.getCurrentUserId()).thenReturn(4L);
        when(preview.render(DEBT_RECOGNITION, original)).thenReturn(pdf);
        when(repository.save(DEBT_RECOGNITION, "deuda.docx", original, pdf, 4L)).thenReturn(version);

        /* Act */
        var result = service.upload(DEBT_RECOGNITION, "deuda.docx", original);

        /* Assert */
        assertThat(result.version()).isEqualTo(1);
        assertThat(result.active()).isFalse();
        verify(repository).save(DEBT_RECOGNITION, "deuda.docx", original, pdf, 4L);
    }

    @Test
    void shouldRejectUploadWhenFileNameContainsAPath() {
        /* Arrange */
        byte[] original = {1};

        /* Act */
        var error = catchThrowableOfType(ValidationException.class,
                () -> service.upload(DEBT_RECOGNITION, "../deuda.docx", original));

        /* Assert */
        assertThat(error.getErrorCode()).isEqualTo(ErrorCode.CONTRACT_TEMPLATE_INVALID);
        verifyNoInteractions(repository, preview, currentUser);
    }

    @Test
    void shouldKeepCatalogUnchangedWhenPreviewFailsValidation() {
        /* Arrange */
        byte[] original = {1};
        when(currentUser.getCurrentUserId()).thenReturn(4L);
        when(preview.render(DEBT_RECOGNITION, original))
                .thenThrow(new ValidationException(ErrorCode.CONTRACT_TEMPLATE_INVALID, "Invalid document"));

        /* Act */
        var error = catchThrowableOfType(ValidationException.class,
                () -> service.upload(DEBT_RECOGNITION, "deuda.docx", original));

        /* Assert */
        assertThat(error.getErrorCode()).isEqualTo(ErrorCode.CONTRACT_TEMPLATE_INVALID);
        verifyNoInteractions(repository);
    }

    @Test
    void shouldRejectPreviewWhenVersionIsAbsent() {
        /* Arrange */
        when(repository.findPreview(DEBT_RECOGNITION, 2)).thenReturn(Optional.empty());

        /* Act */
        var error = catchThrowableOfType(ResourceNotFoundException.class,
                () -> service.preview(DEBT_RECOGNITION, 2));

        /* Assert */
        assertThat(error.getErrorCode()).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
        verifyNoInteractions(preview);
    }

    @Test
    void shouldPassActorAndObservedVersionWhenActivatingTemplate() {
        /* Arrange */
        var instant = OffsetDateTime.parse("2027-01-18T14:00:00Z");
        var active = new ContractTemplateVersion(DEBT_RECOGNITION, 2, "deuda.docx", true,
                instant, 3L, instant, 4L);
        when(currentUser.getCurrentUserId()).thenReturn(4L);
        when(repository.activate(DEBT_RECOGNITION, 2, 1, 4L)).thenReturn(active);

        /* Act */
        var result = service.activate(DEBT_RECOGNITION, 2, 1);

        /* Assert */
        assertThat(result.active()).isTrue();
        assertThat(result.activatedBy()).isEqualTo(4L);
        verify(repository).activate(DEBT_RECOGNITION, 2, 1, 4L);
    }
}
