/*
 * Copyright (C) 2014, The OpenURP Software.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published
 * by the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package org.xurp.qos.evaluation.web.ws.admin

import org.beangle.commons.cdi.BindModule

class DefaultModule extends BindModule {
  override protected def binding(): Unit = {
    bind(classOf[QuestionnairesWS])
    bind(classOf[CourseEvalSearchWS])
    bind(classOf[CourseEvalStatWS])
    bind(classOf[CourseStatWS])
    bind(classOf[CourseStatSearchWS])
    bind(classOf[EvaluateResultWS])
    bind(classOf[EvaluateResultStatWS])
    // 旧 action 的 semest/questis 实例字段已随移植移除，nowire 随之取消
    bind(classOf[EvaluateStatisticsWS])
    bind(classOf[EvaluateStatusStatWS])
    bind(classOf[EvaluateStatusTeacherWS])
    bind(classOf[FeedbackWS])
    bind(classOf[FeedbackSwitchWS])
    bind(classOf[FinalCommentWS])
    bind(classOf[FinalTeacherScoreWS])
    bind(classOf[QuestionnaireClazzWS])
    bind(classOf[QuestionnaireStatWS])
    bind(classOf[QuestionnaireStatSearchWS])
    bind(classOf[QuestionnaireStatTeacherWS])
    bind(classOf[StdEvaluateSwitchWS])
    bind(classOf[DepartEvalStatWS])
    bind(classOf[DepartEvalSearchWS])
    bind(classOf[TextEvaluationSearchWS])
  }
}
