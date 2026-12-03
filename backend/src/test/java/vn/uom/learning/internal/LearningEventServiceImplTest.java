package vn.uom.learning.internal;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;
import vn.uom.content.ContentCatalog;
import vn.uom.identity.StudentDirectory;
import vn.uom.identity.StudentRef;
import vn.uom.learning.*;
import vn.uom.shared.api.ApiException;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class LearningEventServiceImplTest {
    final LearningEventRepository events = mock(LearningEventRepository.class);
    final SkillProgressRepository progress = mock(SkillProgressRepository.class);
    final StudentDirectory students = mock(StudentDirectory.class);
    final ContentCatalog content = mock(ContentCatalog.class);
    final ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
    final Instant now = Instant.parse("2026-12-03T03:00:00Z");
    LearningEventServiceImpl service;

    final UUID studentId = UUID.randomUUID();
    final UUID schoolId = UUID.randomUUID();
    final UUID skill = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        service = new LearningEventServiceImpl(events, progress, students, content, new DefaultMasteryPolicy(), publisher,
                Clock.fixed(now, ZoneOffset.UTC));
        when(students.find(studentId)).thenReturn(Optional.of(new StudentRef(studentId, schoolId, UUID.randomUUID(), "An", "sun", 2)));
        when(content.missingSkills(any())).thenReturn(Set.of());
        when(events.save(any())).thenAnswer(inv -> {
            LearningEvent e = inv.getArgument(0);
            ReflectionTestUtils.setField(e, "id", 42L);
            return e;
        });
        when(progress.findForUpdate(any(), any())).thenAnswer(inv -> Optional.of(newProgress()));
    }

    RecordLearningEvent cmd(String key) {
        return RecordLearningEvent.answer(studentId, LearningModule.HOMEWORK, "hw-1", UUID.randomUUID(), List.of(skill),
                true, BigDecimal.ONE, BigDecimal.ONE, 3000, 1, null, key);
    }

    @Test
    void recordsUpdatesProgressAndPublishes() {
        long id = service.record(cmd("k1"));
        assertThat(id).isEqualTo(42L);
        verify(progress).ensureExists(studentId, skill);
        var captor = ArgumentCaptor.forClass(Object.class);
        verify(publisher).publishEvent(captor.capture());
        LearningEventRecorded ev = (LearningEventRecorded) captor.getValue();
        assertThat(ev.schoolId()).isEqualTo(schoolId);
        assertThat(ev.occurredAt()).isEqualTo(now);
    }

    @Test
    void idempotencyKeyReturnsExistingWithoutSideEffects() {
        LearningEvent existing = mock(LearningEvent.class);
        when(existing.getId()).thenReturn(7L);
        when(events.findByIdempotencyKey("k1")).thenReturn(Optional.of(existing));
        assertThat(service.record(cmd("k1"))).isEqualTo(7L);
        verify(events, never()).save(any());
        verifyNoInteractions(publisher);
    }

    @Test
    void rejectsEventWithoutSkill() {
        var bad = new RecordLearningEvent(studentId, LearningModule.HOMEWORK, "hw-1", null, List.of(), true,
                null, null, null, 1, null, null, null);
        assertThatThrownBy(() -> service.record(bad)).isInstanceOf(ApiException.class)
                .hasMessageContaining("ít nhất một kỹ năng");
    }

    @Test
    void rejectsScoreAboveMax() {
        var bad = new RecordLearningEvent(studentId, LearningModule.EXAM, "ex-1", null, List.of(skill), true,
                new BigDecimal("3"), new BigDecimal("2"), null, 1, null, null, null);
        assertThatThrownBy(() -> service.record(bad)).isInstanceOf(ApiException.class);
    }

    @Test
    void ungradedEssayDoesNotTouchProgress() {
        var essay = new RecordLearningEvent(studentId, LearningModule.EXAM, "ex-1", null, List.of(skill), null,
                null, new BigDecimal("2"), null, 1, null, null, null);
        service.record(essay);
        verify(progress, never()).ensureExists(any(), any());
        verify(publisher).publishEvent(any(LearningEventRecorded.class));
    }

    static SkillProgress newProgress() {
        try {
            var c = SkillProgress.class.getDeclaredConstructor();
            c.setAccessible(true);
            return c.newInstance();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
