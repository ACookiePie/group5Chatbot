package edu.hebust.aldxxgcxy.scsx.group5.chatbot.assistant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.BizException;
import edu.hebust.aldxxgcxy.scsx.group5.chatbot.common.error.ErrorCode;
import java.time.LocalDateTime;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;

class PendingActionServiceTest {

    private PendingActionMapper mapper;
    private ObjectProvider<ActionHandler> handlerProvider;
    private PlatformTransactionManager transactionManager;
    private PendingActionService service;

    @SuppressWarnings("unchecked")
    @BeforeEach
    void setUp() {
        mapper = mock(PendingActionMapper.class);
        handlerProvider = mock(ObjectProvider.class);
        transactionManager = mock(PlatformTransactionManager.class);
        when(handlerProvider.stream()).thenReturn(Stream.empty());
        when(transactionManager.getTransaction(any())).thenReturn(mock(TransactionStatus.class));
        service = new PendingActionService(mapper, handlerProvider, transactionManager);
    }

    @Test
    void proposeReturnsExistingWhenInsertHitsDuplicateKey() {
        PendingAction existing = action(9L, "PROPOSED", LocalDateTime.now().plusMinutes(3));
        when(mapper.selectOne(any())).thenReturn(null, existing);
        when(mapper.insert(any(PendingAction.class))).thenThrow(new DuplicateKeyException("duplicate"));

        PendingAction result = service.propose(command());

        assertEquals(9L, result.getId());
        assertEquals("PROPOSED", result.getStatus());
    }

    @Test
    void proposeLazilyExpiresStaleProposal() {
        PendingAction stale = action(10L, "PROPOSED", LocalDateTime.now().minusSeconds(1));
        when(mapper.selectOne(any())).thenReturn(stale);
        PendingAction expired = action(10L, "EXPIRED", stale.getExpireAt());
        when(mapper.casStatus(10L, "PROPOSED", "EXPIRED")).thenReturn(1);
        when(mapper.selectById(10L)).thenReturn(expired);

        PendingAction result = service.propose(command());

        assertEquals("EXPIRED", result.getStatus());
        verify(mapper).casStatus(10L, "PROPOSED", "EXPIRED");
    }

    @Test
    void confirmRunsHandlerInTransactionAndMarksExecuted() {
        PendingAction pending = action(11L, "PROPOSED", LocalDateTime.now().plusMinutes(3));
        ActionHandler handler = new ActionHandler() {
            @Override
            public String actionType() {
                return "CREATE_APPOINTMENT";
            }

            @Override
            public String execute(PendingAction action) {
                return "{\"appointmentId\":1}";
            }
        };
        when(mapper.selectById(11L)).thenReturn(pending);
        when(handlerProvider.stream()).thenReturn(Stream.of(handler));
        when(mapper.casStatus(11L, "PROPOSED", "CONFIRMED")).thenReturn(1);

        PendingAction result = service.confirm(11L, 7L);

        assertEquals("EXECUTED", result.getStatus());
        assertEquals("{\"appointmentId\":1}", result.getResultJson());
        verify(mapper).markExecuted(11L, "{\"appointmentId\":1}");
        verify(transactionManager).commit(any());
    }

    @Test
    void confirmRollsBackAndMarksFailureOutsideTransactionWithMaskedError() {
        PendingAction pending = action(12L, "PROPOSED", LocalDateTime.now().plusMinutes(3));
        ActionHandler handler = new ActionHandler() {
            @Override
            public String actionType() {
                return "CREATE_APPOINTMENT";
            }

            @Override
            public String execute(PendingAction action) {
                throw new BizException(ErrorCode.BAD_REQUEST, "手机号 13812345678 冲突");
            }
        };
        when(mapper.selectById(12L)).thenReturn(pending);
        when(handlerProvider.stream()).thenReturn(Stream.of(handler));
        when(mapper.casStatus(12L, "PROPOSED", "CONFIRMED")).thenReturn(1);

        BizException error = assertThrows(BizException.class, () -> service.confirm(12L, 7L));

        assertEquals(ErrorCode.BAD_REQUEST, error.getErrorCode());
        verify(transactionManager).rollback(any());
        verify(transactionManager, never()).commit(any());
        verify(mapper, never()).markExecuted(eq(12L), anyString());
        ArgumentCaptor<String> result = ArgumentCaptor.forClass(String.class);
        verify(mapper).markFailed(eq(12L), result.capture());
        assertTrue(result.getValue().contains("138****5678"), result.getValue());
        assertFalse(result.getValue().contains("13812345678"), result.getValue());
    }

    @Test
    void confirmUnexpectedFailureReturnsDefaultMessageAndKeepsRawDetailOutOfResponse() {
        PendingAction pending = action(13L, "PROPOSED", LocalDateTime.now().plusMinutes(3));
        ActionHandler handler = new ActionHandler() {
            @Override
            public String actionType() {
                return "CREATE_APPOINTMENT";
            }

            @Override
            public String execute(PendingAction action) {
                throw new IllegalStateException("SQL 13812345678 failed");
            }
        };
        when(mapper.selectById(13L)).thenReturn(pending);
        when(handlerProvider.stream()).thenReturn(Stream.of(handler));
        when(mapper.casStatus(13L, "PROPOSED", "CONFIRMED")).thenReturn(1);

        BizException error = assertThrows(BizException.class, () -> service.confirm(13L, 7L));

        assertEquals(ErrorCode.INTERNAL_ERROR, error.getErrorCode());
        assertEquals(ErrorCode.INTERNAL_ERROR.getMessage(), error.getMessage());
        verify(transactionManager).rollback(any());
        ArgumentCaptor<String> result = ArgumentCaptor.forClass(String.class);
        verify(mapper).markFailed(eq(13L), result.capture());
        assertTrue(result.getValue().contains("138****5678"), result.getValue());
        assertFalse(result.getValue().contains("13812345678"), result.getValue());
    }

    @Test
    void confirmCasConflictDistinguishesExpiredFromProcessed() {
        PendingAction pending = action(14L, "PROPOSED", LocalDateTime.now().plusMinutes(3));
        PendingAction expired = action(14L, "EXPIRED", pending.getExpireAt());
        when(mapper.selectById(14L)).thenReturn(pending, expired);
        when(mapper.casStatus(14L, "PROPOSED", "CONFIRMED")).thenReturn(0);

        BizException expiredError = assertThrows(BizException.class, () -> service.confirm(14L, 7L));
        assertEquals(ErrorCode.ACTION_NOT_FOUND, expiredError.getErrorCode());

        PendingAction processed = action(14L, "EXECUTED", pending.getExpireAt());
        when(mapper.selectById(14L)).thenReturn(pending, processed);
        BizException processedError = assertThrows(BizException.class, () -> service.confirm(14L, 7L));
        assertEquals(ErrorCode.ACTION_PROCESSED, processedError.getErrorCode());
        verify(mapper, never()).markFailed(eq(14L), anyString());
    }

    @Test
    void confirmAndRejectOnExpiredActionReturnNotFound() {
        PendingAction expired = action(16L, "EXPIRED", LocalDateTime.now().minusMinutes(1));
        when(mapper.selectById(16L)).thenReturn(expired);

        assertEquals(ErrorCode.ACTION_NOT_FOUND,
                assertThrows(BizException.class, () -> service.confirm(16L, 7L)).getErrorCode());
        assertEquals(ErrorCode.ACTION_NOT_FOUND,
                assertThrows(BizException.class, () -> service.reject(16L, 7L)).getErrorCode());
    }

    @Test
    void rejectExpiredCasConflictReturnsProcessedWhenAlreadyHandled() {
        PendingAction pending = action(15L, "PROPOSED", LocalDateTime.now().minusSeconds(1));
        PendingAction executed = action(15L, "EXECUTED", pending.getExpireAt());
        when(mapper.selectById(15L)).thenReturn(pending, executed);
        when(mapper.casStatus(15L, "PROPOSED", "EXPIRED")).thenReturn(0);

        BizException error = assertThrows(BizException.class, () -> service.reject(15L, 7L));

        assertEquals(ErrorCode.ACTION_PROCESSED, error.getErrorCode());
    }

    @Test
    void expireOverdueAlsoFailsStaleConfirmedRows() {
        when(mapper.expireOverdue()).thenReturn(0);
        when(mapper.failStaleConfirmed(any(), anyString())).thenReturn(2);

        service.expireOverdue();

        ArgumentCaptor<String> result = ArgumentCaptor.forClass(String.class);
        verify(mapper).failStaleConfirmed(any(LocalDateTime.class), result.capture());
        assertTrue(result.getValue().contains(PendingActionService.MSG_CONFIRMED_TIMEOUT));
    }

    private static PendingAction action(Long id, String status, LocalDateTime expireAt) {
        PendingAction action = new PendingAction();
        action.setId(id);
        action.setUserId(7L);
        action.setSessionId(1L);
        action.setMessageId(2L);
        action.setToolName("proposeTest");
        action.setActionType("CREATE_APPOINTMENT");
        action.setTitle("测试提案");
        action.setPayloadJson("{}");
        action.setPreviewJson("[]");
        action.setStatus(status);
        action.setIdempotencyKey("key-" + id);
        action.setExpireAt(expireAt);
        return action;
    }

    private static PendingActionService.ProposeCommand command() {
        return new PendingActionService.ProposeCommand(7L, 1L, 2L, "proposeTest", "CREATE_APPOINTMENT",
                "测试提案", "{}", "[]");
    }
}
